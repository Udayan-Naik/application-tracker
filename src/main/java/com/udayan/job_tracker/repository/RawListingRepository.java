package com.udayan.job_tracker.repository;

import com.udayan.job_tracker.model.FeedSource;
import com.udayan.job_tracker.model.RawListing;
import com.udayan.job_tracker.model.RawStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RawListingRepository extends JpaRepository<RawListing, UUID> {

    boolean existsBySourceNameAndSourceJobId(FeedSource sourceName, String sourceJobId);

    /** IDs of the next NEW rows, oldest first. Only IDs are read here; each row is locked separately. */
    @Query(value = """
            SELECT id FROM raw_listings
            WHERE status = 'NEW'
            ORDER BY fetched_at
            LIMIT :batchSize
            """, nativeQuery = true)
    List<UUID> findPendingIds(@Param("batchSize") int batchSize);

    /**
     * Locks one NEW row for the duration of the caller's transaction. SKIP LOCKED means a row
     * another worker already holds is skipped, so two workers never process the same row.
     */
    @Query(value = """
            SELECT * FROM raw_listings
            WHERE id = :id AND status = 'NEW'
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<RawListing> lockNewById(@Param("id") UUID id);

    long countByStatus(RawStatus status);

    /** Deletes rows in the given statuses fetched before the cutoff. Returns how many were deleted. */
    @Modifying
    @Query("delete from RawListing r where r.status in :statuses and r.fetchedAt < :cutoff")
    int deleteFetchedBefore(@Param("statuses") Collection<RawStatus> statuses, @Param("cutoff") Instant cutoff);
}
