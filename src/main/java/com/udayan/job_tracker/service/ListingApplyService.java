package com.udayan.job_tracker.service;

import com.udayan.job_tracker.dto.NewApplication;
import com.udayan.job_tracker.model.ApplicationStatus;
import com.udayan.job_tracker.model.Job;
import com.udayan.job_tracker.model.Listing;
import com.udayan.job_tracker.model.ListingStatus;
import com.udayan.job_tracker.model.WorkMode;
import com.udayan.job_tracker.repository.ListingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.NoSuchElementException;
import java.util.UUID;

/**
 * Turns a Today listing into an application: creates the row in the tracker with status APPLIED and links
 * the listing to it. The listing stays on Today, marked as applied, and the tracker takes over from there.
 */
@Service
public class ListingApplyService {

    private final ListingRepository listings;
    private final ApplicationService applications;

    public ListingApplyService(ListingRepository listings, ApplicationService applications) {
        this.listings = listings;
        this.applications = applications;
    }

    @Transactional
    public Job apply(UUID listingId, LocalDate appliedOn) {
        Listing listing = listings.findById(listingId)
                .orElseThrow(() -> new NoSuchElementException("Listing not found."));
        if (listing.getStatus() == ListingStatus.APPLIED) {
            throw new ListingConflictException("This job is already marked as applied.");
        }
        if (listing.getStatus() == ListingStatus.DISMISSED) {
            throw new ListingConflictException("This job was removed from Today. Restore it before applying.");
        }

        // Uses the same path as logging from the extension, so the duplicate check and status history apply.
        Job job = applications.logApplication(new NewApplication(
                listing.getCompany(),
                listing.getTitle(),
                listing.getUrl(),
                listing.getLocation(),
                listing.getRequiredExperienceMin() == null ? null : listing.getRequiredExperienceMin() + "+ years",
                workModeLabel(listing.getWorkMode()),
                appliedOn,
                ApplicationStatus.APPLIED));

        listing.markApplied(job);
        return job;
    }

    /** The tracker stores work mode in the same labels the extension uses. */
    static String workModeLabel(WorkMode mode) {
        if (mode == null) {
            return null;
        }
        return switch (mode) {
            case REMOTE -> "Remote";
            case HYBRID -> "Hybrid";
            case ON_SITE -> "On-site";
        };
    }

    public static class ListingConflictException extends RuntimeException {
        public ListingConflictException(String message) {
            super(message);
        }
    }
}
