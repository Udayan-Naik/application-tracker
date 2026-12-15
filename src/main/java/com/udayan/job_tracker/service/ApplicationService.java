package com.udayan.job_tracker.service;

import com.udayan.job_tracker.dto.NewApplication;
import com.udayan.job_tracker.dto.UpdateApplication;
import com.udayan.job_tracker.exception.DuplicateApplicationException;
import com.udayan.job_tracker.exception.JobNotFoundException;
import com.udayan.job_tracker.model.ApplicationStatus;
import com.udayan.job_tracker.model.Job;
import com.udayan.job_tracker.model.JobSource;
import com.udayan.job_tracker.repository.JobRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class ApplicationService {

    static final String MANUAL_SOURCE = "MANUAL";

    private final JobRepository jobs;

    public ApplicationService(JobRepository jobs) {
        this.jobs = jobs;
    }

    /** Saves a job logged from the extension, with its first status. */
    @Transactional
    public Job logApplication(NewApplication cmd) {
        String dedupKey = dedupKey(cmd.company(), cmd.title(), cmd.location());
        if (jobs.existsByDedupKey(dedupKey)) {
            throw new DuplicateApplicationException(cmd.company() + " - " + cmd.title());
        }

        Instant now = Instant.now();
        Job job = new Job(cmd.title(), cmd.company(), cmd.location(), dedupKey,
                cmd.status(), cmd.experience(), cmd.jobType(), now);
        job.addSource(new JobSource(job, MANUAL_SOURCE, sha256(cmd.url()), cmd.url(), now));

        jobs.save(job);
        return job;
    }

    /** Changes a job's status and records it in the history, in one transaction. */
    @Transactional
    public Job changeStatus(UUID id, ApplicationStatus status) {
        Job job = jobs.findById(id).orElseThrow(() -> new JobNotFoundException(id));
        job.changeStatus(status, Instant.now());
        return jobs.save(job);
    }

    /**
     * Edits a job's details. If company, title or location changes, the dedup key is
     * recomputed and checked against other jobs. A changed link updates the manual source.
     */
    @Transactional
    public Job updateDetails(UUID id, UpdateApplication cmd) {
        Job job = jobs.findById(id).orElseThrow(() -> new JobNotFoundException(id));
        Instant now = Instant.now();

        String dedupKey = dedupKey(cmd.company(), cmd.title(), cmd.location());
        if (jobs.existsByDedupKeyAndIdNot(dedupKey, id)) {
            throw new DuplicateApplicationException(cmd.company() + " - " + cmd.title());
        }
        job.updateDetails(cmd.title(), cmd.company(), cmd.location(), dedupKey,
                cmd.experience(), cmd.jobType());

        if (cmd.url() != null && !cmd.url().isBlank()) {
            String sourceJobId = sha256(cmd.url());
            if (jobs.countOtherJobsWithSource(sourceJobId, id) > 0) {
                throw new DuplicateApplicationException(cmd.url());
            }
            job.getSources().stream()
                    .filter(s -> MANUAL_SOURCE.equals(s.getSourceName()))
                    .findFirst()
                    .ifPresentOrElse(
                            s -> s.changeUrl(cmd.url(), sourceJobId, now),
                            () -> job.addSource(new JobSource(job, MANUAL_SOURCE, sourceJobId, cmd.url(), now)));
        }

        return jobs.save(job);
    }

    @Transactional
    public void delete(UUID id) {
        Job job = jobs.findById(id).orElseThrow(() -> new JobNotFoundException(id));
        jobs.delete(job);
    }

    /** Duplicates are matched on normalized company, title, and location. */
    static String dedupKey(String company, String title, String location) {
        String raw = Job.normalize(company) + "|" + Job.normalize(title) + "|"
                + (location == null ? "" : Job.normalize(location));
        return sha256(raw);
    }

    static String sha256(String text) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
