package com.udayan.job_tracker.repository;

import com.udayan.job_tracker.model.Listing;
import com.udayan.job_tracker.model.ListingStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The ranking queries behind today's list and the AI shortlist, run against a real Postgres. */
class ListingQueriesTest extends PostgresRepositoryTest {

    private static final Instant NOW = Instant.parse("2027-02-15T03:00:00Z");

    @Autowired ListingRepository listings;
    @Autowired EntityManager em;

    @Test
    void bestByStatusPutsAiScoredListingsBeforeRuleOnlyOnes() {
        Listing ruleOnlyHigh = listing("rule-high", 90, null, NOW);
        Listing aiLow = listing("ai-low", 20, 20, NOW);
        Listing aiHigh = listing("ai-high", 50, 90, NOW);
        flushAndClear();

        List<Listing> best = listings.findBestByStatus(ListingStatus.NEW, PageRequest.of(0, 10));

        assertThat(best).extracting(Listing::getId)
                .containsExactly(aiHigh.getId(), aiLow.getId(), ruleOnlyHigh.getId());
    }

    @Test
    void bestByStatusBreaksScoreTiesByNewestPosting() {
        Listing older = listing("older", 50, null, NOW.minusSeconds(86_400));
        Listing newer = listing("newer", 50, null, NOW);
        flushAndClear();

        assertThat(listings.findBestByStatus(ListingStatus.NEW, PageRequest.of(0, 10)))
                .extracting(Listing::getId).containsExactly(newer.getId(), older.getId());
    }

    @Test
    void bestByStatusHonoursTheLimitAndOnlyReturnsTheRequestedStatus() {
        listing("a", 80, null, NOW);
        listing("b", 70, null, NOW);
        Listing dismissed = listing("c", 99, null, NOW);
        dismissed.dismiss();
        flushAndClear();

        List<Listing> best = listings.findBestByStatus(ListingStatus.NEW, PageRequest.of(0, 1));

        assertThat(best).hasSize(1);
        assertThat(best.get(0).getStatus()).isEqualTo(ListingStatus.NEW);
        assertThat(best.get(0).getRuleScore()).isEqualTo(80);
    }

    @Test
    void shortlistHoldsTopRuleScoredListingsWithoutAnAiScore() {
        Listing top = listing("top", 80, null, NOW);
        Listing second = listing("second", 60, null, NOW);
        listing("already-scored", 95, 70, NOW);
        Listing dismissed = listing("dismissed", 99, null, NOW);
        dismissed.dismiss();
        flushAndClear();

        assertThat(listings.findShortlist(ListingStatus.NEW, PageRequest.of(0, 10)))
                .extracting(Listing::getId).containsExactly(top.getId(), second.getId());
    }

    @Test
    void shortlistIsCappedAtTheRequestedSize() {
        listing("a", 80, null, NOW);
        listing("b", 70, null, NOW);
        listing("c", 60, null, NOW);
        flushAndClear();

        assertThat(listings.findShortlist(ListingStatus.NEW, PageRequest.of(0, 2))).hasSize(2);
    }

    private Listing listing(String key, int ruleScore, Integer aiScore, Instant postedAt) {
        Listing listing = new Listing("key-" + key + "-" + UUID.randomUUID(), "Backend Engineer", "Acme", null,
                null, null, null, null, "https://example.com/" + key, postedAt, NOW);
        listing.applyRuleScore(ruleScore, "{}");
        if (aiScore != null) {
            listing.applyAiScore(aiScore, "reason", "test-model");
        }
        return listings.save(listing);
    }

    private void flushAndClear() {
        em.flush();
        em.clear();
    }
}
