package com.udayan.job_tracker.dto;

/**
 * Fields extracted from a job page. Any field can be null when the page doesn't state it clearly.
 * The date is not extracted: the extension fills it with today's date. jobType is Hybrid, Remote or On-site.
 */
public record ParsedJob(
        String company,
        String title,
        String location,
        String experience,
        String jobType
) {
}
