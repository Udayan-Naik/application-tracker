package com.udayan.job_tracker.repository;

import com.udayan.job_tracker.model.FeedSource;
import com.udayan.job_tracker.model.ListingSource;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ListingSourceRepository extends JpaRepository<ListingSource, UUID> {

    /** Finds the copy of a listing that a given source already returned, to avoid storing it twice. */
    Optional<ListingSource> findBySourceNameAndSourceJobId(FeedSource sourceName, String sourceJobId);
}
