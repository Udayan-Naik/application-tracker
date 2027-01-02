package com.udayan.job_tracker.repository;

import com.udayan.job_tracker.model.Listing;
import com.udayan.job_tracker.model.ListingStatus;
import com.udayan.job_tracker.service.FeedService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** How {@link FeedService#selectForToday} fills the daily list, against a real Postgres. */
class FeedSelectionTest extends PostgresRepositoryTest {

    private static final Instant NOW = Instant.parse("2027-02-15T03:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2027, 2, 15);

    @Autowired ListingRepository listings;
    @Autowired EntityManager em;

    @Test
    void picksTheBestListingsUpToTheDailyLimit() {
        Listing best = listing("best", 90);
        Listing second = listing("second", 80);
        Listing left = listing("left", 10);
        flushAndClear();

        int selected = feed().selectForToday(TODAY, 2);
        flushAndClear();

        assertThat(selected).isEqualTo(2);
        assertThat(status(best)).isEqualTo(ListingStatus.SHOWN);
        assertThat(status(second)).isEqualTo(ListingStatus.SHOWN);
        assertThat(status(left)).isEqualTo(ListingStatus.NEW);
        assertThat(listings.findById(best.getId()).orElseThrow().getShownOn()).isEqualTo(TODAY);
    }

    @Test
    void countsListingsAlreadyShownTodayAgainstTheLimit() {
        Listing alreadyShown = listing("shown", 50);
        alreadyShown.markShown(TODAY);
        listing("a", 90);
        listing("b", 80);
        flushAndClear();

        int selected = feed().selectForToday(TODAY, 2);

        assertThat(selected).isEqualTo(1);
    }

    @Test
    void selectsNothingWhenTheListIsAlreadyFull() {
        Listing shown = listing("shown", 50);
        shown.markShown(TODAY);
        listing("a", 90);
        flushAndClear();

        assertThat(feed().selectForToday(TODAY, 1)).isZero();
    }

    @Test
    void doesNotCountListingsShownOnOtherDays() {
        Listing yesterday = listing("yesterday", 50);
        yesterday.markShown(TODAY.minusDays(1));
        listing("a", 90);
        flushAndClear();

        assertThat(feed().selectForToday(TODAY, 1)).isEqualTo(1);
    }

    @Test
    void aDismissedListingFreesItsSlotForTheNextBest() {
        Listing first = listing("first", 90);
        listing("next", 80);
        flushAndClear();
        FeedService feed = feed();
        feed.selectForToday(TODAY, 1);
        flushAndClear();

        first = listings.findById(first.getId()).orElseThrow();
        first.dismiss();
        flushAndClear();
        int refilled = feed.selectForToday(TODAY, 1);

        assertThat(refilled).isEqualTo(1);
    }

    @Test
    void anAppliedListingFreesItsSlotToo() {
        Listing first = listing("first", 90);
        listing("next", 80);
        flushAndClear();
        FeedService feed = feed();
        feed.selectForToday(TODAY, 1);
        flushAndClear();

        em.createNativeQuery("update listings set status = 'APPLIED' where id = :id")
                .setParameter("id", first.getId()).executeUpdate();
        flushAndClear();

        assertThat(feed.selectForToday(TODAY, 1)).isEqualTo(1);
    }

    /** selectForToday only uses the listing repository. */
    private FeedService feed() {
        return new FeedService(null, null, null, null, listings, null, null);
    }

    private ListingStatus status(Listing listing) {
        return listings.findById(listing.getId()).orElseThrow().getStatus();
    }

    private Listing listing(String key, int ruleScore) {
        Listing listing = new Listing("key-" + key + "-" + UUID.randomUUID(), "Backend Engineer", "Acme", null,
                null, null, null, null, "https://example.com/" + key, NOW, NOW);
        listing.applyRuleScore(ruleScore, "{}");
        return listings.save(listing);
    }

    private void flushAndClear() {
        em.flush();
        em.clear();
    }
}
