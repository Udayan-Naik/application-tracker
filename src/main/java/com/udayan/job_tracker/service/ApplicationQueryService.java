package com.udayan.job_tracker.service;

import com.udayan.job_tracker.model.ApplicationStatus;
import com.udayan.job_tracker.model.Job;
import com.udayan.job_tracker.repository.JobRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ApplicationQueryService {

    private final JobRepository jobs;

    public ApplicationQueryService(JobRepository jobs) {
        this.jobs = jobs;
    }

    /** The job logged for this link, if any. Used by the popup to show its current status. */
    @Transactional(readOnly = true)
    public Optional<JobView> findByUrl(String url) {
        return jobs.findByUrl(url).map(JobView::from);
    }

    /** All jobs, newest first. Mapped inside the transaction so the lazy lists load. */
    @Transactional(readOnly = true)
    public List<JobView> findAll() {
        return jobs.findAll(Sort.by(Sort.Direction.DESC, "firstSeenAt"))
                .stream()
                .map(JobView::from)
                .toList();
    }

    public record JobView(
            UUID id,
            String title,
            String company,
            String location,
            String experience,
            String jobType,
            ApplicationStatus status,
            String source,
            String url,
            Instant firstSeenAt,
            List<HistoryView> history
    ) {
        static JobView from(Job job) {
            var source = job.getSources().stream().findFirst();
            return new JobView(
                    job.getId(),
                    job.getTitle(),
                    job.getCompany(),
                    job.getLocation(),
                    job.getExperience(),
                    job.getJobType(),
                    job.getApplicationStatus(),
                    source.map(s -> s.getSourceName()).orElse(null),
                    source.map(s -> s.getSourceUrl()).orElse(null),
                    job.getFirstSeenAt(),
                    job.getHistory().stream()
                            .map(h -> new HistoryView(h.getToStatus(), h.getChangedAt()))
                            .toList());
        }
    }

    public record HistoryView(ApplicationStatus status, Instant changedAt) {
    }
}
