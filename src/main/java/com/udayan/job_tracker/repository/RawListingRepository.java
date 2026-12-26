package com.udayan.job_tracker.repository;

import com.udayan.job_tracker.model.FeedSource;
import com.udayan.job_tracker.model.RawListing;
import com.udayan.job_tracker.model.RawStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface RawListingRepository extends JpaRepository<RawListing, UUID> {

    boolean existsBySourceNameAndSourceJobId(FeedSource sourceName, String sourceJobId);

    /**
     * Takes the next batch of NEW rows for processing. SKIP LOCKED means two workers never
     * pick the same row. Must run inside a transaction, because the locks are held until commit.
     */
    @Query(value = """
            SELECT * FROM raw_listings
            WHERE status = 'NEW'
            ORDER BY fetched_at
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<RawListing> lockNextBatch(@Param("batchSize") int batchSize);

    long countByStatus(RawStatus status);
}
