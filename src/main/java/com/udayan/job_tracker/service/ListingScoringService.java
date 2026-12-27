package com.udayan.job_tracker.service;

import com.udayan.job_tracker.integration.gemini.GeminiScoreParser;
import com.udayan.job_tracker.integration.gemini.GeminiScorer;
import com.udayan.job_tracker.model.Listing;
import com.udayan.job_tracker.model.ListingStatus;
import com.udayan.job_tracker.model.Profile;
import com.udayan.job_tracker.repository.ListingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Second-stage AI screening. Sends the top rule-scored listings that have no AI score yet, in batches, and
 * saves only validated scores. A listing the model skips, or a batch that fails, stays unscored and is
 * tried again on the next run. A quota error stops the run.
 */
@Service
public class ListingScoringService {

    private static final Logger log = LoggerFactory.getLogger(ListingScoringService.class);
    private static final int DESCRIPTION_LIMIT = 1500;

    private final ListingRepository listings;
    private final PreferencesService preferences;
    private final GeminiScorer scorer;
    private final GeminiScoreParser parser;
    private final TransactionTemplate tx;
    private final int batchSize;
    private final int shortlistSize;
    private final long pauseBetweenBatchesMs;

    public ListingScoringService(ListingRepository listings, PreferencesService preferences,
                                 GeminiScorer scorer, GeminiScoreParser parser, TransactionTemplate tx,
                                 @Value("${jobtracker.scoring.gemini.batch-size}") int batchSize,
                                 @Value("${jobtracker.scoring.gemini.shortlist-size}") int shortlistSize,
                                 @Value("${jobtracker.scoring.gemini.pause-between-batches-ms}") long pauseBetweenBatchesMs) {
        this.listings = listings;
        this.preferences = preferences;
        this.scorer = scorer;
        this.parser = parser;
        this.tx = tx;
        this.batchSize = batchSize;
        this.shortlistSize = shortlistSize;
        this.pauseBetweenBatchesMs = pauseBetweenBatchesMs;
    }

    public record Summary(int requested, int scored, int skipped, boolean quotaReached) {
    }

    /** Scores the current AI shortlist. Called after rule scoring, so the shortlist reflects this refresh. */
    public Summary scorePending() {
        Profile profile = preferences.getProfile();
        List<UUID> shortlistIds = listings.findShortlist(ListingStatus.NEW, PageRequest.of(0, shortlistSize))
                .stream().map(Listing::getId).toList();

        int scored = 0;
        int skipped = 0;
        boolean quotaReached = false;

        for (int start = 0; start < shortlistIds.size(); start += batchSize) {
            List<UUID> batchIds = shortlistIds.subList(start, Math.min(start + batchSize, shortlistIds.size()));
            if (start > 0) {
                pause();
            }
            try {
                int got = scoreBatch(profile, batchIds);
                scored += got;
                skipped += batchIds.size() - got;
            } catch (RuntimeException e) {
                if (isQuotaError(e)) {
                    log.warn("Model quota reached; {} shortlisted listing(s) left for the next run",
                            shortlistIds.size() - start);
                    quotaReached = true;
                    skipped += shortlistIds.size() - start;
                    break;
                }
                log.warn("Model batch failed, batch left unscored: {}", rootCause(e), e);
                skipped += batchIds.size();
            }
        }
        return new Summary(shortlistIds.size(), scored, skipped, quotaReached);
    }

    /** Returns how many listings in the batch got a validated score. */
    private int scoreBatch(Profile profile, List<UUID> batchIds) {
        // Read the listings in their own transaction, so the model call happens outside any open transaction.
        List<GeminiScorer.Job> jobs = tx.execute(status ->
                listings.findAllById(batchIds).stream().map(ListingScoringService::toJob).toList());

        String answer = scorer.scoreBatch(profile, jobs);
        Set<UUID> sent = jobs.stream().map(GeminiScorer.Job::id).collect(java.util.stream.Collectors.toSet());
        Map<UUID, GeminiScoreParser.Fit> fits = parser.parse(answer, sent);

        Integer count = tx.execute(status -> {
            int applied = 0;
            for (Listing listing : listings.findAllById(fits.keySet())) {
                GeminiScoreParser.Fit fit = fits.get(listing.getId());
                listing.applyAiScore(fit.fit(), fit.reason(), scorer.model());
                applied++;
            }
            return applied;
        });
        return count == null ? 0 : count;
    }

    private static GeminiScorer.Job toJob(Listing listing) {
        String description = listing.getDescriptionSnippet();
        if (description != null && description.length() > DESCRIPTION_LIMIT) {
            description = description.substring(0, DESCRIPTION_LIMIT);
        }
        return new GeminiScorer.Job(
                listing.getId(),
                listing.getTitle(),
                listing.getCompany(),
                Arrays.asList(listing.getSkills()),
                description);
    }

    /** The provider wraps its real error; this returns the innermost one so the log shows the actual cause. */
    static String rootCause(Throwable error) {
        Throwable t = error;
        while (t.getCause() != null && t.getCause() != t) {
            t = t.getCause();
        }
        return t.getClass().getSimpleName() + ": " + t.getMessage();
    }

    /** The provider reports quota exhaustion as a 429 or RESOURCE_EXHAUSTED somewhere in the cause chain. */
    static boolean isQuotaError(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            String message = t.getMessage();
            if (message != null && (message.contains("429") || message.contains("RESOURCE_EXHAUSTED"))) {
                return true;
            }
        }
        return false;
    }

    private void pause() {
        try {
            Thread.sleep(pauseBetweenBatchesMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Scoring interrupted", e);
        }
    }
}
