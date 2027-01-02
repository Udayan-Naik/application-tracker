package com.udayan.job_tracker.service;

import com.udayan.job_tracker.model.ListingStatus;
import com.udayan.job_tracker.model.RawStatus;
import com.udayan.job_tracker.repository.ListingRepository;
import com.udayan.job_tracker.repository.RawListingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;

/**
 * Deletes old feed data. Listings that were never acted on (NEW, SHOWN) or that you dismissed are removed once
 * their posting date is older than the retention period. Applied and saved listings are kept, because
 * applications link back to them. Processed and failed raw rows are removed by fetch date. Raw rows still waiting
 * to be processed (NEW) are never touched.
 *
 * Deleting is safe for deduplication only because the job source never returns postings anywhere near this old.
 * Keep the retention period well above the source's window (freehire: about 10 days), or old postings could
 * come back as new.
 */
@Service
public class ListingCleanupService {

    static final Set<ListingStatus> DELETABLE_LISTINGS = EnumSet.of(
            ListingStatus.NEW, ListingStatus.SHOWN, ListingStatus.DISMISSED);
    static final Set<RawStatus> DELETABLE_RAW = EnumSet.of(RawStatus.PROCESSED, RawStatus.FAILED);

    private final ListingRepository listings;
    private final RawListingRepository rawListings;
    private final Duration retention;

    public ListingCleanupService(ListingRepository listings, RawListingRepository rawListings,
                                 @Value("${jobtracker.cleanup.retention-days}") int retentionDays) {
        if (retentionDays < 1) {
            throw new IllegalArgumentException("jobtracker.cleanup.retention-days must be at least 1");
        }
        this.listings = listings;
        this.rawListings = rawListings;
        this.retention = Duration.ofDays(retentionDays);
    }

    public record Result(int listingsDeleted, int rawListingsDeleted) {
    }

    /** Deletes everything older than the retention period, measured back from {@code now}. */
    @Transactional
    public Result cleanup(Instant now) {
        Instant cutoff = now.minus(retention);
        int deletedListings = listings.deleteOlderThan(DELETABLE_LISTINGS, cutoff);
        int deletedRaw = rawListings.deleteFetchedBefore(DELETABLE_RAW, cutoff);
        return new Result(deletedListings, deletedRaw);
    }
}
