package com.udayan.job_tracker.service;

import com.udayan.job_tracker.dto.ImportRow;
import com.udayan.job_tracker.model.Job;
import com.udayan.job_tracker.model.JobSource;
import com.udayan.job_tracker.repository.JobRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;

/** Saves one imported row in its own transaction, so one bad row doesn't stop the import. */
@Service
class CsvRowImporter {

    private static final ZoneId IMPORT_ZONE = ZoneId.of("Asia/Kolkata");

    private final JobRepository jobs;

    CsvRowImporter(JobRepository jobs) {
        this.jobs = jobs;
    }

    /** Returns false if the job already exists (matched on company, title, location). */
    @Transactional
    public boolean save(ImportRow row) {
        String dedupKey = ApplicationService.dedupKey(row.company(), row.title(), row.location());
        if (jobs.existsByDedupKey(dedupKey)) {
            return false;
        }

        Instant appliedAt = row.appliedOn().atStartOfDay(IMPORT_ZONE).toInstant();
        Job job = new Job(row.title(), row.company(), row.location(), dedupKey,
                row.status(), row.experience(), row.jobType(), appliedAt);

        String sourceJobId = row.url() != null ? ApplicationService.sha256(row.url()) : dedupKey;
        job.addSource(new JobSource(job, ApplicationService.MANUAL_SOURCE, sourceJobId, row.url(), appliedAt));

        jobs.save(job);
        return true;
    }
}
