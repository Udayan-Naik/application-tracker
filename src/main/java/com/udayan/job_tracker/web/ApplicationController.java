package com.udayan.job_tracker.web;

import com.udayan.job_tracker.domain.ApplicationStatus;
import com.udayan.job_tracker.domain.Job;
import com.udayan.job_tracker.tracking.ApplicationQueryService;
import com.udayan.job_tracker.tracking.ApplicationQueryService.JobView;
import com.udayan.job_tracker.tracking.ApplicationService;
import com.udayan.job_tracker.tracking.NewApplication;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/applications")
public class ApplicationController {

    private final ApplicationService service;
    private final ApplicationQueryService queries;

    public ApplicationController(ApplicationService service, ApplicationQueryService queries) {
        this.service = service;
        this.queries = queries;
    }

    /** All logged applications, newest first. */
    @GetMapping
    public List<JobView> list() {
        return queries.findAll();
    }

    /** The logged job for this link, or 404 if it hasn't been logged. */
    @GetMapping("/by-url")
    public ResponseEntity<JobView> byUrl(@RequestParam String url) {
        return queries.findByUrl(url)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationResponse create(@Valid @RequestBody ApplicationRequest req) {
        Job job = service.logApplication(new NewApplication(
                req.company(),
                req.title(),
                req.url(),
                req.location(),
                req.experience(),
                req.jobType(),
                req.date(),
                ApplicationStatus.fromInput(req.status())));

        return new ApplicationResponse(job.getId(), job.getApplicationStatus().getSheetLabel());
    }

    /** Changes the status, e.g. {"status": "Rejected"}. Each change is added to the history. */
    @PatchMapping("/{id}/status")
    public ApplicationResponse changeStatus(@PathVariable UUID id,
                                            @Valid @RequestBody StatusUpdate req) {
        Job job = service.changeStatus(id, ApplicationStatus.fromInput(req.status()));
        return new ApplicationResponse(job.getId(), job.getApplicationStatus().getSheetLabel());
    }

    public record ApplicationResponse(UUID id, String status) {
    }

    public record StatusUpdate(@NotBlank String status) {
    }
}
