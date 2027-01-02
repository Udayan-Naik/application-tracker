package com.udayan.job_tracker.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Starts the daily feed refresh on the cron in {@code jobtracker.ingestion.cron}. Uses the same entry point as
 * the UI, so a scheduled run is skipped, not overlapped, if a manual refresh is still running.
 * The schedule is read once at startup; changing it needs a restart.
 */
@Component
public class FeedScheduler {

    private static final Logger log = LoggerFactory.getLogger(FeedScheduler.class);

    private final FeedRunService runs;

    public FeedScheduler(FeedRunService runs) {
        this.runs = runs;
    }

    @Scheduled(cron = "${jobtracker.ingestion.cron}")
    void refresh() {
        try {
            FeedRunService.Snapshot run = runs.start();
            log.info("Scheduled refresh {} started", run.id());
        } catch (FeedRunService.RunInProgressException e) {
            log.info("Scheduled refresh skipped: a refresh is already running");
        }
    }
}
