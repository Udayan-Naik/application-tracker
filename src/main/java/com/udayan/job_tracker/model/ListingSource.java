package com.udayan.job_tracker.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/** One source's copy of a listing. Several of these can point at the same Listing after dedup. */
@Entity
@Table(name = "listing_sources")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ListingSource {

    @Id
    private UUID id = UUID.randomUUID();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "listing_id", nullable = false)
    private Listing listing;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_name", nullable = false, length = 50)
    private FeedSource sourceName;

    @Column(name = "source_job_id", nullable = false, length = 200)
    private String sourceJobId;

    @Column(name = "source_url", length = 2000)
    private String sourceUrl;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    public ListingSource(Listing listing, FeedSource sourceName, String sourceJobId,
                         String sourceUrl, Instant lastSeenAt) {
        this.listing = listing;
        this.sourceName = sourceName;
        this.sourceJobId = sourceJobId;
        this.sourceUrl = sourceUrl;
        this.lastSeenAt = lastSeenAt;
    }

    public void touch(Instant at) {
        this.lastSeenAt = at;
    }
}
