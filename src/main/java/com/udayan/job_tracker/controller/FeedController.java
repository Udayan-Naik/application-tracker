package com.udayan.job_tracker.controller;

import com.udayan.job_tracker.model.EmploymentType;
import com.udayan.job_tracker.model.Listing;
import com.udayan.job_tracker.model.ListingStatus;
import com.udayan.job_tracker.model.WorkMode;
import com.udayan.job_tracker.service.FeedRunService;
import com.udayan.job_tracker.service.FeedService;
import com.udayan.job_tracker.service.ListingApplyService;
import com.udayan.job_tracker.exception.DuplicateApplicationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@RestController
@RequestMapping("/feed")
public class FeedController {

    private final FeedService feed;
    private final FeedRunService runs;
    private final ListingApplyService applyService;

    public FeedController(FeedService feed, FeedRunService runs, ListingApplyService applyService) {
        this.feed = feed;
        this.runs = runs;
        this.applyService = applyService;
    }

    /** Today's listings, best match first. */
    @GetMapping("/today")
    public List<TodayListing> today() {
        return feed.forDay(feed.today()).stream().map(TodayListing::from).toList();
    }

    /** Starts a refresh in the background and returns its id at once. Poll GET /feed/refresh/{id} for progress. */
    @PostMapping("/refresh")
    public ResponseEntity<FeedRunService.Snapshot> startRefresh() {
        return ResponseEntity.accepted().body(runs.start());
    }

    /** The most recent run, so a reloaded page can resume watching it. 204 if no run has happened yet. */
    @GetMapping("/refresh/current")
    public ResponseEntity<FeedRunService.Snapshot> currentRefresh() {
        return runs.current()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/refresh/{id}")
    public ResponseEntity<FeedRunService.Snapshot> refreshStatus(@PathVariable UUID id) {
        return runs.find(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** Creates the tracker row for this job with status APPLIED and marks the listing as applied. */
    @PostMapping("/listings/{id}/apply")
    public ResponseEntity<java.util.Map<String, String>> apply(@PathVariable UUID id) {
        var job = applyService.apply(id, feed.today());
        feed.refillToday();
        return ResponseEntity.ok(java.util.Map.of("jobId", job.getId().toString()));
    }

    @ExceptionHandler({ListingApplyService.ListingConflictException.class, DuplicateApplicationException.class})
    public ResponseEntity<String> conflict(RuntimeException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(e.getMessage());
    }

    /** A refresh is already running; return that run so the client can follow it instead. */
    @ExceptionHandler(FeedRunService.RunInProgressException.class)
    public ResponseEntity<FeedRunService.Snapshot> alreadyRunning(FeedRunService.RunInProgressException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(e.running());
    }

    /** Removes a posting from today's list so it doesn't come back. Applied listings are refused (409). */
    @DeleteMapping("/listings/{id}")
    public ResponseEntity<Void> removeListing(@PathVariable UUID id) {
        feed.dismiss(id);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(FeedService.ListingNotRemovableException.class)
    public ResponseEntity<String> notRemovable(FeedService.ListingNotRemovableException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(e.getMessage());
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<String> notFound(NoSuchElementException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
    }

    public record TodayListing(UUID id, String title, String company, String location,
                               WorkMode workMode, EmploymentType jobType, String url,
                               Instant postedAt, ListingStatus status) {

        static TodayListing from(Listing l) {
            return new TodayListing(l.getId(), l.getTitle(), l.getCompany(), l.getLocation(),
                    l.getWorkMode(), l.getJobType(), l.getUrl(), l.getPostedAt(), l.getStatus());
        }
    }
}
