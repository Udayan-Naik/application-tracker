package com.udayan.job_tracker.tracking;

import com.udayan.job_tracker.domain.ApplicationStatus;
import com.udayan.job_tracker.domain.Job;
import com.udayan.job_tracker.domain.JobRepository;
import com.udayan.job_tracker.domain.JobSource;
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
