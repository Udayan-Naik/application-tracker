package com.udayan.job_tracker.repository;

import com.udayan.job_tracker.model.FeedSource;
import com.udayan.job_tracker.model.Listing;
import com.udayan.job_tracker.model.ListingSource;
import com.udayan.job_tracker.model.ListingStatus;
import com.udayan.job_tracker.model.RawListing;
import com.udayan.job_tracker.model.RawStatus;
import com.udayan.job_tracker.service.ListingCleanupService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the cleanup deletes against a real Postgres (started in Docker), with the real Flyway migrations applied.
 * Each test rolls back, so tests do not see each other's rows.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
@Import(ListingCleanupService.class)
@TestPropertySource(properties = "jobtracker.cleanup.retention-days=30")
class ListingCleanupRepositoryTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private static final Instant NOW = Instant.parse("2027-02-15T03:00:00Z");
    private static final Instant OLD = NOW.minus(40, ChronoUnit.DAYS);
    private static final Instant RECENT = NOW.minus(5, ChronoUnit.DAYS);

    @Autowired ListingCleanupService cleanup;
    @Autowired ListingRepository listings;
    @Autowired RawListingRepository rawListings;
    @Autowired EntityManager em;

    @Test
    void deletesOldNewShownAndDismissedListings() {
        Listing oldNew = listing("a", OLD);
        Listing oldShown = listing("b", OLD);
        oldShown.markShown(NOW.atZone(java.time.ZoneOffset.UTC).toLocalDate().minusDays(40));
        Listing oldDismissed = listing("c", OLD);
        oldDismissed.dismiss();
        flushAndClear();

        ListingCleanupService.Result result = cleanup.cleanup(NOW);
        flushAndClear();

        assertThat(result.listingsDeleted()).isEqualTo(3);
        assertThat(listings.existsById(oldNew.getId())).isFalse();
        assertThat(listings.existsById(oldShown.getId())).isFalse();
        assertThat(listings.existsById(oldDismissed.getId())).isFalse();
    }

    @Test
    void keepsRecentListings() {
        Listing recent = listing("a", RECENT);
        flushAndClear();

        cleanup.cleanup(NOW);
        flushAndClear();

        assertThat(listings.existsById(recent.getId())).isTrue();
    }

    @Test
    void keepsOldAppliedAndSavedListings() {
        Listing saved = listing("a", OLD);
        saved.save();
        Listing applied = listing("b", OLD);
        flushAndClear();
        // Applying normally links a tracker job; the status alone is what the cleanup looks at.
        em.createNativeQuery("update listings set status = 'APPLIED' where id = :id")
                .setParameter("id", applied.getId()).executeUpdate();
        flushAndClear();

        ListingCleanupService.Result result = cleanup.cleanup(NOW);
        flushAndClear();

        assertThat(result.listingsDeleted()).isZero();
        assertThat(listings.findById(saved.getId())).get().extracting(Listing::getStatus).isEqualTo(ListingStatus.SAVED);
        assertThat(listings.findById(applied.getId())).get().extracting(Listing::getStatus).isEqualTo(ListingStatus.APPLIED);
    }

    @Test
    void usesFirstSeenDateWhenThereIsNoPostingDate() {
        Listing oldNoDate = listing("a", null, OLD);
        Listing recentNoDate = listing("b", null, RECENT);
        flushAndClear();

        cleanup.cleanup(NOW);
        flushAndClear();

        assertThat(listings.existsById(oldNoDate.getId())).isFalse();
        assertThat(listings.existsById(recentNoDate.getId())).isTrue();
    }

    @Test
    void judgesByPostingDateNotByWhenItWasFirstSeen() {
        // Posted long ago but only fetched recently: still old.
        Listing oldPostingSeenRecently = listing("a", OLD, RECENT);
        flushAndClear();

        cleanup.cleanup(NOW);
        flushAndClear();

        assertThat(listings.existsById(oldPostingSeenRecently.getId())).isFalse();
    }

    @Test
    void deletingAListingAlsoDeletesItsSourceRows() {
        Listing old = listing("a", OLD);
        em.persist(new ListingSource(old, FeedSource.FREEHIRE, "slug-a", "https://example.com/a", OLD));
        flushAndClear();

        cleanup.cleanup(NOW);
        flushAndClear();

        Number remaining = (Number) em.createNativeQuery(
                "select count(*) from listing_sources where listing_id = :id")
                .setParameter("id", old.getId()).getSingleResult();
        assertThat(remaining.intValue()).isZero();
    }

    @Test
    void deletesOldProcessedAndFailedRawRowsButKeepsPendingAndRecentOnes() {
        RawListing oldProcessed = raw("p", OLD);
        oldProcessed.markProcessed(OLD);
        RawListing oldFailed = raw("f", OLD);
        oldFailed.recordFailure("boom", 1, OLD);
        RawListing oldPending = raw("n", OLD);
        RawListing recentProcessed = raw("r", RECENT);
        recentProcessed.markProcessed(RECENT);
        flushAndClear();

        ListingCleanupService.Result result = cleanup.cleanup(NOW);
        flushAndClear();

        assertThat(result.rawListingsDeleted()).isEqualTo(2);
        assertThat(rawListings.existsById(oldProcessed.getId())).isFalse();
        assertThat(rawListings.existsById(oldFailed.getId())).isFalse();
        assertThat(rawListings.findById(oldPending.getId())).get().extracting(RawListing::getStatus).isEqualTo(RawStatus.NEW);
        assertThat(rawListings.existsById(recentProcessed.getId())).isTrue();
    }

    private Listing listing(String key, Instant postedAt) {
        return listing(key, postedAt, postedAt);
    }

    private Listing listing(String key, Instant postedAt, Instant firstSeenAt) {
        Listing listing = new Listing("key-" + key + "-" + UUID.randomUUID(), "Backend Engineer", "Acme", null,
                null, null, null, null, "https://example.com/" + key, postedAt, firstSeenAt);
        return listings.save(listing);
    }

    private RawListing raw(String slug, Instant fetchedAt) {
        return rawListings.save(new RawListing(FeedSource.FREEHIRE, slug + "-" + UUID.randomUUID(), "{}", fetchedAt));
    }

    private void flushAndClear() {
        em.flush();
        em.clear();
    }
}
