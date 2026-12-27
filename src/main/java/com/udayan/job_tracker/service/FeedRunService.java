package com.udayan.job_tracker.service;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Runs feed refreshes in the background, one at a time. A request starts a run and returns straight away;
 * the client polls for progress. Only one run can be active, so a second request while one is running is
 * refused instead of starting an overlapping run.
 */
@Service
public class FeedRunService {

    private static final Logger log = LoggerFactory.getLogger(FeedRunService.class);

    private final FeedService feed;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "feed-refresh");
        t.setDaemon(true);
        return t;
    });

    /** The most recent run. Earlier runs are not kept. */
    private volatile Run current;

    public FeedRunService(FeedService feed) {
        this.feed = feed;
    }

    /** Starts a refresh. Throws {@link RunInProgressException} if one is already running. */
    public synchronized Snapshot start() {
        if (current != null && current.isRunning()) {
            throw new RunInProgressException(current.snapshot());
        }
        Run run = new Run(UUID.randomUUID(), Instant.now());
        current = run;
        executor.submit(() -> execute(run));
        return run.snapshot();
    }

    public Optional<Snapshot> find(UUID id) {
        Run run = current;
        return run != null && run.id.equals(id) ? Optional.of(run.snapshot()) : Optional.empty();
    }

    public Optional<Snapshot> current() {
        return Optional.ofNullable(current).map(Run::snapshot);
    }

    private void execute(Run run) {
        try {
            FeedService.RunResult result = feed.refresh(run::setStage);
            run.finish(result);
            log.info("Refresh {} finished: {} shown today", run.id, result.shownToday());
        } catch (RuntimeException e) {
            log.error("Refresh {} failed", run.id, e);
            run.fail(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }

    /** Thrown when a refresh is requested while another is still running. Carries the running run. */
    public static class RunInProgressException extends RuntimeException {
        private final Snapshot running;

        public RunInProgressException(Snapshot running) {
            super("A refresh is already running.");
            this.running = running;
        }

        public Snapshot running() {
            return running;
        }
    }

    public record Snapshot(UUID id, String state, String stage, Instant startedAt, Instant finishedAt,
                           FeedService.RunResult result, String error) {
    }

    /** Mutable state for one run. Fields are volatile because the client reads them from other threads. */
    static final class Run {
        private final UUID id;
        private final Instant startedAt;
        private volatile String state = "RUNNING";
        private volatile String stage = "STARTING";
        private volatile Instant finishedAt;
        private volatile FeedService.RunResult result;
        private volatile String error;

        Run(UUID id, Instant startedAt) {
            this.id = id;
            this.startedAt = startedAt;
        }

        boolean isRunning() {
            return "RUNNING".equals(state);
        }

        void setStage(String stage) {
            this.stage = stage;
        }

        void finish(FeedService.RunResult result) {
            this.result = result;
            this.finishedAt = Instant.now();
            this.state = "DONE";
        }

        void fail(String message) {
            this.error = message;
            this.finishedAt = Instant.now();
            this.state = "FAILED";
        }

        Snapshot snapshot() {
            return new Snapshot(id, state, stage, startedAt, finishedAt, result, error);
        }
    }
}
