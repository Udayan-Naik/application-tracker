package com.udayan.job_tracker.service;

import com.udayan.job_tracker.model.Listing;
import com.udayan.job_tracker.model.ListingStatus;
import com.udayan.job_tracker.model.Profile;
import com.udayan.job_tracker.repository.ListingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Deterministic first-stage score, recomputed for every undecided listing on each refresh. No API calls.
 * Up to 60 points for matched skills (15 each, capped), 25 for a substring match between a target title
 * and the job title, and 15 for recency. Unmatched listing skills add nothing and subtract nothing.
 */
@Service
public class RuleScoringService {

    static final int SKILL_POINTS = 60;
    /** Points per matched skill, capped at SKILL_POINTS. Unmatched skills never subtract. */
    static final int POINTS_PER_SKILL = 15;
    static final int TITLE_POINTS = 25;
    static final int RECENCY_POINTS = 15;
    static final int RECENCY_WINDOW_DAYS = 15;

    private static final Map<String, String> ALIASES = Map.of(
            "spring boot", "spring",
            "postgres", "postgresql",
            "node js", "node-js",
            "nodejs", "node-js");

    private final ListingRepository listings;
    private final ObjectMapper mapper;

    public RuleScoringService(ListingRepository listings, ObjectMapper mapper) {
        this.listings = listings;
        this.mapper = mapper;
    }

    public record Result(int score, String detailsJson) {
    }

    /** Scores every undecided listing against the current profile. Returns how many were scored. */
    @Transactional
    public int scoreUndecided(Profile profile, Instant now) {
        List<Listing> undecided = listings.findUndecided(ListingStatus.NEW);
        for (Listing listing : undecided) {
            Result r = score(listing.getTitle(), Arrays.asList(listing.getSkills()),
                    listing.getPostedAt(), listing.getFirstSeenAt(), profile, now);
            listing.applyRuleScore(r.score(), r.detailsJson());
        }
        return undecided.size();
    }

    public Result score(String title, List<String> listingSkills, Instant postedAt, Instant firstSeenAt,
                        Profile profile, Instant now) {
        Set<String> listingSet = listingSkills.stream()
                .map(RuleScoringService::normalizeSkill)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());

        List<String> matchedSkills = new java.util.ArrayList<>();
        for (String skill : profile.getSkills()) {
            String key = normalizeSkill(skill);
            if (!key.isEmpty() && listingSet.contains(key) && !matchedSkills.contains(key)) {
                matchedSkills.add(key);
            }
        }
        int skillPoints = Math.min(SKILL_POINTS, matchedSkills.size() * POINTS_PER_SKILL);

        String lowerTitle = title == null ? "" : title.toLowerCase(Locale.ROOT);
        boolean titleMatch = false;
        for (String target : profile.getTargetTitles()) {
            String t = target.toLowerCase(Locale.ROOT).trim();
            if (!t.isEmpty() && lowerTitle.contains(t)) {
                titleMatch = true;
                break;
            }
        }
        int titlePoints = titleMatch ? TITLE_POINTS : 0;

        Instant age = postedAt != null ? postedAt : firstSeenAt;
        long ageDays = Math.max(0, Duration.between(age, now).toDays());
        int recencyPoints = (int) Math.round(RECENCY_POINTS
                * Math.max(0.0, 1.0 - (double) ageDays / RECENCY_WINDOW_DAYS));

        int total = skillPoints + titlePoints + recencyPoints;

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("matchedSkills", matchedSkills);
        details.put("titleMatch", titleMatch);
        details.put("ageDays", ageDays);
        details.put("skillPoints", skillPoints);
        details.put("titlePoints", titlePoints);
        details.put("recencyPoints", recencyPoints);
        return new Result(total, mapper.writeValueAsString(details));
    }

    /** Lowercase, collapse spaces, apply aliases, then join words with hyphens to match freehire's tags. */
    static String normalizeSkill(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        s = ALIASES.getOrDefault(s, s);
        return s.replace(' ', '-');
    }
}
