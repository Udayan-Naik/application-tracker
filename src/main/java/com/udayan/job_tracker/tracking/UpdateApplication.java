package com.udayan.job_tracker.tracking;

public record UpdateApplication(
        String company,
        String title,
        String url,
        String location,
        String experience,
        String jobType
) {
}
