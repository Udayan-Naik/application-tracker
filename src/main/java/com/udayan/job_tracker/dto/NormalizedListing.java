package com.udayan.job_tracker.dto;

import com.udayan.job_tracker.model.EmploymentType;
import com.udayan.job_tracker.model.WorkMode;

import java.time.Instant;

/** A job in the shape the listings table stores it. Built from a raw row, before any filtering or scoring. */
public record NormalizedListing(
        String dedupKey,
        String title,
        String company,
        String location,
        WorkMode workMode,
        EmploymentType jobType,
        Integer requiredExperienceMin,
        String descriptionSnippet,
        String url,
        Instant postedAt) {
}
