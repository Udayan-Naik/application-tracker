package com.udayan.job_tracker.parsing;

/**
 * Fields extracted from a job page. Any field can be null when the page doesn't state it clearly.
 * date is dd/MM/yyyy, matching the extension's date field; jobType is Hybrid, Remote or On-site.
 */
public record ParsedJob(
        String company,
        String title,
        String location,
        String date,
        String experience,
        String jobType
) {
}
