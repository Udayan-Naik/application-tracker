package com.udayan.job_tracker.service;

import com.udayan.job_tracker.dto.NormalizedListing;
import com.udayan.job_tracker.integration.freehire.FreehireNormalizer;
import com.udayan.job_tracker.model.FeedSource;
import com.udayan.job_tracker.model.Listing;
import com.udayan.job_tracker.model.RawListing;
import com.udayan.job_tracker.repository.ListingRepository;
import com.udayan.job_tracker.repository.RawListingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Step 2 of the daily run: turns NEW raw rows into listings, skipping duplicates. New listings are saved
 * unscored; the scoring step fills in the model score before selection.
 *
 * Each row runs in its own transaction. If one row fails, only its work is rolled back, and the
 * failure is recorded in a separate transaction. The row stays NEW and is retried on the next run,
 * until it has used up its attempts and is marked FAILED, so one bad row cannot block the rest.
 */
@Service
public class FeedProcessor {

    private static final int BATCH_SIZE = 200;
    private static final int MAX_ATTEMPTS = 3;

    private final RawListingRepository rawListings;
    private final ListingRepository listings;
    private final ObjectMapper mapper;
    private final TransactionTemplate tx;

    public FeedProcessor(RawListingRepository rawListings, ListingRepository listings, ObjectMapper mapper,
                         TransactionTemplate tx) {
        this.rawListings = rawListings;
        this.listings = listings;
        this.mapper = mapper;
        this.tx = tx;
    }

    /** Processes one batch. Returns how many new listings were created. */
    public int processPending() {
        int created = 0;
        for (UUID id : rawListings.findPendingIds(BATCH_SIZE)) {
            try {
                Integer count = tx.execute(status -> processRow(id));
                created += count == null ? 0 : count;
            } catch (RuntimeException e) {
                recordFailure(id, e);
            }
        }
        return created;
    }

    /** Runs inside its own transaction. Returns 1 if a listing was created, 0 otherwise. */
    private int processRow(UUID id) {
        Optional<RawListing> locked = rawListings.lockNewById(id).stream().findFirst();
        if (locked.isEmpty()) {
            return 0; // already processed, or locked by another worker
        }
        RawListing row = locked.get();
        Instant now = Instant.now();

        int created = 0;
        JsonNode job = mapper.readTree(row.getRawJson());
        Optional<NormalizedListing> normalized = normalize(row, job);
        if (normalized.isPresent()) {
            NormalizedListing n = normalized.get();
            if (!listings.existsByDedupKey(n.dedupKey())) {
                Listing listing = toListing(n, now);
                listing.recordSkills(FreehireNormalizer.skills(job).toArray(new String[0]));
                listings.save(listing); // unscored until the scoring step runs
                created = 1;
            }
        }
        row.markProcessed(now);
        return created;
    }

    /** Runs in a new transaction, because the failed one has been rolled back. */
    private void recordFailure(UUID id, RuntimeException cause) {
        String message = cause.getClass().getSimpleName() + ": " + cause.getMessage();
        tx.executeWithoutResult(status ->
                rawListings.findById(id).ifPresent(row -> row.recordFailure(message, MAX_ATTEMPTS, Instant.now())));
    }

    private Optional<NormalizedListing> normalize(RawListing row, JsonNode job) {
        if (row.getSourceName() != FeedSource.FREEHIRE) {
            throw new IllegalStateException("No normalizer for source " + row.getSourceName());
        }
        return FreehireNormalizer.normalize(job);
    }

    private static Listing toListing(NormalizedListing n, Instant now) {
        return new Listing(
                n.dedupKey(),
                n.title(),
                n.company(),
                n.location(),
                n.workMode(),
                n.jobType(),
                n.requiredExperienceMin(),
                n.descriptionSnippet(),
                n.url(),
                n.postedAt(),
                now);
    }
}
