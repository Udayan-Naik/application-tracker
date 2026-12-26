package com.udayan.job_tracker.service;

import com.udayan.job_tracker.model.Listing;
import com.udayan.job_tracker.model.ListingStatus;
import com.udayan.job_tracker.model.SearchPreferences;
import com.udayan.job_tracker.repository.ListingRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

/**
 * Runs the daily feed: fetch, process, then fill today's list up to the daily limit.
 * Used by the on-demand refresh now and by the scheduler later.
 */
@Service
public class FeedService {

    private final FeedFetcher fetcher;
    private final FeedProcessor processor;
    private final ListingRepository listings;
    private final PreferencesService preferences;
    private final TransactionTemplate tx;

    public FeedService(FeedFetcher fetcher, FeedProcessor processor, ListingRepository listings,
                       PreferencesService preferences, TransactionTemplate tx) {
        this.fetcher = fetcher;
        this.processor = processor;
        this.listings = listings;
        this.preferences = preferences;
        this.tx = tx;
    }

    public RunResult refresh() {
        FeedFetcher.FetchSummary fetched = fetcher.fetchAll();
        int processed = processor.processPending();
        SearchPreferences prefs = preferences.getSearchPreferences();
        // Called through a TransactionTemplate, not directly: a self-call would skip the @Transactional proxy
        // and the shown-today changes would never be saved.
        Integer shown = tx.execute(status -> selectForToday(today(), prefs.getDailyLimit()));
        return new RunResult(fetched, processed, shown == null ? 0 : shown);
    }

    /**
     * Marks the newest undecided listings as shown today, until the day's total reaches the limit.
     * Listings shown earlier stay as they are.
     */
    @Transactional
    public int selectForToday(LocalDate day, int dailyLimit) {
        long alreadyShown = listings.countByShownOn(day);
        long room = dailyLimit - alreadyShown;
        if (room <= 0) {
            return 0;
        }
        List<Listing> candidates = listings.findNewestByStatus(ListingStatus.NEW, PageRequest.of(0, (int) room));
        candidates.forEach(listing -> listing.markShown(day));
        return candidates.size();
    }

    /** Listings shown on a day, newest posting first. */
    @Transactional(readOnly = true)
    public List<Listing> forDay(LocalDate day) {
        return listings.findByShownOnOrderByScoreDesc(day).stream()
                .sorted(Comparator.comparing(FeedService::sortTime).reversed())
                .toList();
    }

    public LocalDate today() {
        return LocalDate.now(ZoneId.systemDefault());
    }

    private static Instant sortTime(Listing listing) {
        return listing.getPostedAt() != null ? listing.getPostedAt() : listing.getFirstSeenAt();
    }

    public record RunResult(FeedFetcher.FetchSummary fetch, int listingsCreated, int shownToday) {
    }
}
