package com.udayan.job_tracker.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "job_sources",
        uniqueConstraints = @UniqueConstraint(name = "uq_job_sources_source", columnNames = {"source_name", "source_job_id"}))
public class JobSource {

    @Id
    private UUID id = UUID.randomUUID();

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)
    private Job job;

    @Column(name = "source_name", nullable = false, length = 50)
    private String sourceName;

    @Column(name = "source_job_id", nullable = false, length = 200)
    private String sourceJobId;

    @Column(name = "source_url", length = 2000)
    private String sourceUrl;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    protected JobSource() {
    }

    public JobSource(Job job, String sourceName, String sourceJobId, String sourceUrl, Instant now) {
        this.job = job;
        this.sourceName = sourceName;
        this.sourceJobId = sourceJobId;
        this.sourceUrl = sourceUrl;
        this.lastSeenAt = now;
    }

    public String getSourceName() { return sourceName; }
    public String getSourceUrl() { return sourceUrl; }

    public void changeUrl(String url, String sourceJobId, Instant now) {
        this.sourceUrl = url;
        this.sourceJobId = sourceJobId;
        this.lastSeenAt = now;
    }
}
