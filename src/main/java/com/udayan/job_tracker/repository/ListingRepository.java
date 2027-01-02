package com.udayan.job_tracker.repository;

import com.udayan.job_tracker.model.Listing;
import com.udayan.job_tracker.model.ListingStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ListingRepository extends JpaRepository<Listing, UUID> {

    Optional<Listing> findByDedupKey(String dedupKey);

    boolean existsByDedupKey(String dedupKey);

    /** The Today view: listings shown on a given day, highest score first. */
    List<Listing> findByShownOnOrderByScoreDesc(LocalDate shownOn);

    /** Counts everything shown on a day, whatever its status now, so applying doesn't free up a slot. */
    long countByShownOn(LocalDate shownOn);

    /** Listings still on a day's list. Applied and removed listings leave the list, which frees their slot. */
    long countByShownOnAndStatus(LocalDate shownOn, ListingStatus status);

    /** Today's candidates: AI-scored listings first (by final score), then rule-only listings by final score. */
    @Query("select l from Listing l where l.status = :status "
            + "order by case when l.aiScore is null then 1 else 0 end, l.score desc, "
            + "coalesce(l.postedAt, l.firstSeenAt) desc")
    List<Listing> findBestByStatus(@Param("status") ListingStatus status, Pageable pageable);

    /** Every undecided listing, so the rule score can be recomputed on each refresh. */
    @Query("select l from Listing l where l.status = :status")
    List<Listing> findUndecided(@Param("status") ListingStatus status);

    /** Top rule-scored listings that the model has not scored yet: the AI shortlist. */
    @Query("select l from Listing l where l.status = :status and l.aiScore is null "
            + "order by l.ruleScore desc, coalesce(l.postedAt, l.firstSeenAt) desc")
    List<Listing> findShortlist(@Param("status") ListingStatus status, Pageable pageable);

    /**
     * Deletes listings in the given statuses whose posting date (or first-seen date, when the source gave none)
     * is before the cutoff. Returns how many were deleted. The database cascades to listing_sources.
     */
    @Modifying
    @Query("delete from Listing l where l.status in :statuses and coalesce(l.postedAt, l.firstSeenAt) < :cutoff")
    int deleteOlderThan(@Param("statuses") Collection<ListingStatus> statuses, @Param("cutoff") Instant cutoff);
}
