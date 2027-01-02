package com.udayan.job_tracker.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Runs the old-data cleanup on the cron in {@code jobtracker.cleanup.cron}. Separate from the feed refresh, which
 * is slow and depends on model quota. The schedule is read once at startup; changing it needs a restart.
 */
@Component
public class CleanupScheduler {

    private static final Logger log = LoggerFactory.getLogger(CleanupScheduler.class);

    private final ListingCleanupService cleanup;

    public CleanupScheduler(ListingCleanupService cleanup) {
        this.cleanup = cleanup;
    }

    @Scheduled(cron = "${jobtracker.cleanup.cron}")
    void run() {
        ListingCleanupService.Result result = cleanup.cleanup(Instant.now());
        log.info("Cleanup deleted {} listing(s) and {} raw row(s)", result.listingsDeleted(), result.rawListingsDeleted());
    }
}
