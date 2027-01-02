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
import java.util.NoSuchElementException;
import java.util.UUID;

/**
 * Runs the daily feed: fetch, process, then fill today's list up to the daily limit.
 * Used by the on-demand refresh now and by the scheduler later.
 */
@Service
public class FeedService {

    private final FeedFetcher fetcher;
    private final FeedProcessor processor;
    private final ListingScoringService scoring;
    private final RuleScoringService ruleScoring;
    private final ListingRepository listings;
    private final PreferencesService preferences;
    private final TransactionTemplate tx;

    public FeedService(FeedFetcher fetcher, FeedProcessor processor, ListingScoringService scoring,
                       RuleScoringService ruleScoring,
                       ListingRepository listings, PreferencesService preferences, TransactionTemplate tx) {
        this.fetcher = fetcher;
        this.processor = processor;
        this.scoring = scoring;
        this.ruleScoring = ruleScoring;
        this.listings = listings;
        this.preferences = preferences;
        this.tx = tx;
    }

    public RunResult refresh(java.util.function.Consumer<String> progress) {
        progress.accept("FETCHING");
        FeedFetcher.FetchSummary fetched = fetcher.fetchAll();
        progress.accept("PROCESSING");
        int processed = processor.processPending();
        progress.accept("RULE_SCORING");
        ruleScoring.scoreUndecided(preferences.getProfile(), java.time.Instant.now());
        progress.accept("AI_SCORING");
        ListingScoringService.Summary scored = scoring.scorePending();
        progress.accept("SELECTING");
        SearchPreferences prefs = preferences.getSearchPreferences();
        // Called through a TransactionTemplate, not directly: a self-call would skip the @Transactional proxy
        // and the shown-today changes would never be saved.
        Integer shown = tx.execute(status -> selectForToday(today(), prefs.getDailyLimit()));
        return new RunResult(fetched, processed, scored, shown == null ? 0 : shown);
    }

    /**
     * Marks the newest undecided listings as shown today, until the day's total reaches the limit.
     * Listings shown earlier stay as they are.
     */
    @Transactional
    public int selectForToday(LocalDate day, int dailyLimit) {
        long alreadyShown = listings.countByShownOnAndStatus(day, ListingStatus.SHOWN);
        long room = dailyLimit - alreadyShown;
        if (room <= 0) {
            return 0;
        }
        List<Listing> candidates = listings.findBestByStatus(ListingStatus.NEW, PageRequest.of(0, (int) room));
        candidates.forEach(listing -> listing.markShown(day));
        return candidates.size();
    }

    /** Listings shown on a day, best score first, then newest posting. */
    @Transactional(readOnly = true)
    public List<Listing> forDay(LocalDate day) {
        return listings.findByShownOnOrderByScoreDesc(day).stream()
                .filter(l -> l.getStatus() == ListingStatus.SHOWN)
                .sorted(Comparator.comparingInt(Listing::getScore).reversed()
                        .thenComparing(FeedService::sortTime, Comparator.reverseOrder()))
                .toList();
    }

    /**
     * Removes a posting from the daily list. The row is kept with status DISMISSED, so the fetcher's dedup
     * check stops the same posting being added again. Applied listings are part of the tracker and cannot be
     * removed here. The freed slot is filled straight away.
     */
    @Transactional
    public void dismiss(UUID id) {
        Listing listing = listings.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Listing not found."));
        if (listing.getStatus() == ListingStatus.APPLIED) {
            throw new ListingNotRemovableException(
                    "This listing is now an application. Change its status in the tracker instead.");
        }
        listing.dismiss();
        selectForToday(today(), preferences.getSearchPreferences().getDailyLimit());
    }

    /** Fills any free slots on today's list. Called after a listing leaves the list. */
    @Transactional
    public void refillToday() {
        selectForToday(today(), preferences.getSearchPreferences().getDailyLimit());
    }

    public LocalDate today() {
        return LocalDate.now(ZoneId.systemDefault());
    }

    private static Instant sortTime(Listing listing) {
        return listing.getPostedAt() != null ? listing.getPostedAt() : listing.getFirstSeenAt();
    }

    public record RunResult(FeedFetcher.FetchSummary fetch, int listingsCreated,
                            ListingScoringService.Summary scoring, int shownToday) {
    }

    public static class ListingNotRemovableException extends RuntimeException {
        public ListingNotRemovableException(String message) {
            super(message);
        }
    }
}
