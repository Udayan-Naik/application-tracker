package com.udayan.job_tracker.repository;

import com.udayan.job_tracker.model.Listing;
import com.udayan.job_tracker.model.ListingStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ListingRepository extends JpaRepository<Listing, UUID> {

    Optional<Listing> findByDedupKey(String dedupKey);

    boolean existsByDedupKey(String dedupKey);

    /** The Today view: listings shown on a given day, highest score first. */
    List<Listing> findByShownOnOrderByScoreDesc(LocalDate shownOn);

    /** Counts today's listings that are still undecided. */
    long countByShownOnAndStatus(LocalDate shownOn, ListingStatus status);

    /** Counts everything shown on a day, whatever its status now, so applying doesn't free up a slot. */
    long countByShownOn(LocalDate shownOn);

    /** Newest first by posting date, falling back to when the listing was first seen. */
    @Query("select l from Listing l where l.status = :status "
            + "order by coalesce(l.postedAt, l.firstSeenAt) desc")
    List<Listing> findNewestByStatus(@Param("status") ListingStatus status, Pageable pageable);
}
