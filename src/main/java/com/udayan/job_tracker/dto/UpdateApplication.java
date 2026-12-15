package com.udayan.job_tracker.dto;

public record UpdateApplication(
        String company,
        String title,
        String url,
        String location,
        String experience,
        String jobType
) {
}
