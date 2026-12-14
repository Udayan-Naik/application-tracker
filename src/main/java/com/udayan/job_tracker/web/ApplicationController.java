package com.udayan.job_tracker.web;

import com.udayan.job_tracker.domain.ApplicationStatus;
import com.udayan.job_tracker.domain.Job;
import com.udayan.job_tracker.parsing.JobPageParser;
import com.udayan.job_tracker.parsing.ParsedJob;
import com.udayan.job_tracker.tracking.ApplicationQueryService;
import com.udayan.job_tracker.tracking.ApplicationQueryService.JobView;
import com.udayan.job_tracker.tracking.ApplicationService;
import com.udayan.job_tracker.tracking.NewApplication;
import com.udayan.job_tracker.tracking.UpdateApplication;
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
    private final JobPageParser pageParser;

    public ApplicationController(ApplicationService service,
                                 ApplicationQueryService queries,
                                 JobPageParser pageParser) {
        this.service = service;
        this.queries = queries;
        this.pageParser = pageParser;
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

    /**
     * Extracts job fields from page text the extension couldn't parse itself.
     * Nothing is saved here; the user reviews the fields and logs them separately.
     */
    @PostMapping("/parse")
    public ParsedJob parse(@Valid @RequestBody ParseRequest req) {
        return pageParser.parse(req.url(), req.text());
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

    @PutMapping("/{id}")
    public ApplicationResponse updateDetails(@PathVariable UUID id,
                                             @Valid @RequestBody ApplicationDetailsRequest req) {
        Job job = service.updateDetails(id, new UpdateApplication(
                req.company(),
                req.title(),
                req.url(),
                req.location(),
                req.experience(),
                req.jobType()));
        return new ApplicationResponse(job.getId(), job.getApplicationStatus().getSheetLabel());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }

    public record ApplicationResponse(UUID id, String status) {
    }

    public record StatusUpdate(@NotBlank String status) {
    }
}
