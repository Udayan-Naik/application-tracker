package com.udayan.job_tracker.service;

import com.udayan.job_tracker.model.Listing;
import com.udayan.job_tracker.model.Profile;
import com.udayan.job_tracker.model.ListingStatus;
import com.udayan.job_tracker.repository.ListingRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RuleScoringServiceTest {

    private static final Instant NOW = Instant.parse("2027-02-15T03:00:00Z");

    private final ObjectMapper mapper = JsonMapper.builder().build();
    private final ListingRepository listings = mock(ListingRepository.class);
    private final RuleScoringService service = new RuleScoringService(listings, mapper);

    // skills

    @Test
    void awardsFifteenPointsPerMatchedSkill() {
        RuleScoringService.Result r = score("Engineer", List.of("java", "spring", "redis"),
                profile(List.of("java", "spring"), List.of()), NOW);

        assertThat(details(r).path("skillPoints").asInt()).isEqualTo(30);
        assertThat(r.score()).isEqualTo(30 + 15); // plus full recency
    }

    @Test
    void capsSkillPointsAtSixty() {
        List<String> many = List.of("a", "b", "c", "d", "e", "f");
        RuleScoringService.Result r = score("Engineer", many, profile(many, List.of()), NOW);

        assertThat(details(r).path("skillPoints").asInt()).isEqualTo(RuleScoringService.SKILL_POINTS);
    }

    @Test
    void unmatchedSkillsNeitherAddNorSubtract() {
        RuleScoringService.Result matchOnly = score("Engineer", List.of("java"),
                profile(List.of("java"), List.of()), NOW);
        RuleScoringService.Result withExtras = score("Engineer", List.of("java", "cobol", "fortran"),
                profile(List.of("java", "rust"), List.of()), NOW);

        assertThat(withExtras.score()).isEqualTo(matchOnly.score());
    }

    @Test
    void skillMatchingIgnoresCaseAndSurroundingSpaces() {
        RuleScoringService.Result r = score("Engineer", List.of(" Java "),
                profile(List.of("JAVA"), List.of()), NOW);

        assertThat(details(r).path("matchedSkills").get(0).asString()).isEqualTo("java");
    }

    @Test
    void aSkillListedTwiceInTheProfileCountsOnce() {
        RuleScoringService.Result r = score("Engineer", List.of("java"),
                profile(List.of("java", "Java"), List.of()), NOW);

        assertThat(details(r).path("skillPoints").asInt()).isEqualTo(RuleScoringService.POINTS_PER_SKILL);
    }

    // title

    @Test
    void awardsTitlePointsForACaseInsensitiveSubstringMatch() {
        RuleScoringService.Result r = score("Senior Backend Engineer", List.of(),
                profile(List.of(), List.of("backend engineer")), NOW);

        assertThat(details(r).path("titleMatch").asBoolean()).isTrue();
        assertThat(details(r).path("titlePoints").asInt()).isEqualTo(RuleScoringService.TITLE_POINTS);
    }

    @Test
    void titlePointsAreAwardedOnceEvenWhenSeveralTargetsMatch() {
        RuleScoringService.Result r = score("Backend Java Engineer", List.of(),
                profile(List.of(), List.of("backend", "java engineer")), NOW);

        assertThat(details(r).path("titlePoints").asInt()).isEqualTo(RuleScoringService.TITLE_POINTS);
    }

    @Test
    void noTitlePointsWhenNothingMatchesOrTheTitleIsMissing() {
        assertThat(details(score("Designer", List.of(), profile(List.of(), List.of("engineer")), NOW))
                .path("titlePoints").asInt()).isZero();
        assertThat(details(score(null, List.of(), profile(List.of(), List.of("engineer")), NOW))
                .path("titlePoints").asInt()).isZero();
    }

    @Test
    void aBlankTargetTitleDoesNotMatchEverything() {
        RuleScoringService.Result r = score("Anything", List.of(), profile(List.of(), List.of("  ")), NOW);

        assertThat(details(r).path("titleMatch").asBoolean()).isFalse();
    }

    // recency

    @Test
    void aListingPostedNowGetsFullRecencyPoints() {
        RuleScoringService.Result r = service.score("x", List.of(), NOW, NOW, profile(List.of(), List.of()), NOW);

        assertThat(details(r).path("recencyPoints").asInt()).isEqualTo(RuleScoringService.RECENCY_POINTS);
    }

    @Test
    void recencyFallsToZeroAtTheWindowAndStaysThere() {
        Instant atWindow = NOW.minus(Duration.ofDays(RuleScoringService.RECENCY_WINDOW_DAYS));
        Instant wayOlder = NOW.minus(Duration.ofDays(200));

        assertThat(recency(atWindow, null)).isZero();
        assertThat(recency(wayOlder, null)).isZero();
    }

    @Test
    void recencyDecaysLinearlyInBetween() {
        // 3 of 15 days old: 15 * (1 - 3/15) = 12
        assertThat(recency(NOW.minus(Duration.ofDays(3)), null)).isEqualTo(12);
    }

    @Test
    void usesFirstSeenDateWhenThereIsNoPostingDate() {
        assertThat(recency(null, NOW)).isEqualTo(RuleScoringService.RECENCY_POINTS);
        assertThat(recency(null, NOW.minus(Duration.ofDays(30)))).isZero();
    }

    @Test
    void aPostingDateInTheFutureIsTreatedAsBrandNew() {
        assertThat(recency(NOW.plus(Duration.ofDays(2)), null)).isEqualTo(RuleScoringService.RECENCY_POINTS);
    }

    // total

    @Test
    void totalAddsSkillTitleAndRecencyPoints() {
        RuleScoringService.Result r = service.score("Backend Engineer", List.of("java", "spring"), NOW, NOW,
                profile(List.of("java", "spring"), List.of("backend")), NOW);

        assertThat(r.score()).isEqualTo(30 + 25 + 15);
    }

    @Test
    void theBestPossibleScoreIsOneHundred() {
        List<String> skills = List.of("a", "b", "c", "d");
        RuleScoringService.Result r = service.score("Backend Engineer", skills, NOW, NOW,
                profile(skills, List.of("backend")), NOW);

        assertThat(r.score()).isEqualTo(100);
    }

    // scoreUndecided

    @Test
    void scoreUndecidedAppliesTheRuleScoreToEveryUndecidedListing() {
        Listing match = listing("Backend Engineer", new String[]{"java"});
        Listing noMatch = listing("Designer", new String[]{"figma"});
        when(listings.findUndecided(ListingStatus.NEW)).thenReturn(List.of(match, noMatch));

        int scored = service.scoreUndecided(profile(List.of("java"), List.of("backend")), NOW);

        assertThat(scored).isEqualTo(2);
        assertThat(match.getRuleScore()).isEqualTo(15 + 25 + 15);
        assertThat(noMatch.getRuleScore()).isEqualTo(15);
        assertThat(match.getScore()).isEqualTo(match.getRuleScore());
    }

    // helpers

    private RuleScoringService.Result score(String title, List<String> listingSkills, Profile profile, Instant now) {
        return service.score(title, listingSkills, now, now, profile, now);
    }

    private int recency(Instant postedAt, Instant firstSeenAt) {
        Instant seen = firstSeenAt != null ? firstSeenAt : NOW;
        return details(service.score("x", List.of(), postedAt, seen, profile(List.of(), List.of()), NOW))
                .path("recencyPoints").asInt();
    }

    private JsonNode details(RuleScoringService.Result result) {
        return mapper.readTree(result.detailsJson());
    }

    private static Profile profile(List<String> skills, List<String> targetTitles) {
        Profile profile = mock(Profile.class);
        when(profile.getSkills()).thenReturn(skills.toArray(new String[0]));
        when(profile.getTargetTitles()).thenReturn(targetTitles.toArray(new String[0]));
        return profile;
    }

    private static Listing listing(String title, String[] skills) {
        Listing listing = new Listing("key-" + title, title, "Acme", null, null, null, null, null,
                "https://example.com", NOW, NOW);
        listing.recordSkills(skills);
        return listing;
    }
}
