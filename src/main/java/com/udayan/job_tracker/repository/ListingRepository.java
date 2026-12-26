package com.udayan.job_tracker.repository;

import com.udayan.job_tracker.model.Listing;
import com.udayan.job_tracker.model.ListingStatus;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
