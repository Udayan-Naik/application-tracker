package com.udayan.job_tracker.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/** A listing as the source returned it, waiting to be normalized and scored. */
@Entity
@Table(name = "raw_listings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RawListing {

    @Id
    private UUID id = UUID.randomUUID();

    @Enumerated(EnumType.STRING)
    @Column(name = "source_name", nullable = false, length = 50)
    private FeedSource sourceName;

    @Column(name = "source_job_id", nullable = false, length = 200)
    private String sourceJobId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_json", nullable = false, columnDefinition = "jsonb")
    private String rawJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RawStatus status = RawStatus.NEW;

    @Column(nullable = false)
    private int attempts = 0;

    @Column(name = "last_error")
    private String lastError;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    public RawListing(FeedSource sourceName, String sourceJobId, String rawJson, Instant fetchedAt) {
        this.sourceName = sourceName;
        this.sourceJobId = sourceJobId;
        this.rawJson = rawJson;
        this.fetchedAt = fetchedAt;
    }

    public void markProcessed(Instant at) {
        this.status = RawStatus.PROCESSED;
        this.processedAt = at;
        this.lastError = null;
    }

    /** Records a failed attempt. Marks the row FAILED once it has used up its attempts. */
    public void recordFailure(String error, int maxAttempts, Instant at) {
        this.attempts++;
        this.lastError = error;
        this.processedAt = at;
        if (this.attempts >= maxAttempts) {
            this.status = RawStatus.FAILED;
        }
    }
}
