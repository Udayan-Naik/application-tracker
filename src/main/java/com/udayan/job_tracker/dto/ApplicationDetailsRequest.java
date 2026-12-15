package com.udayan.job_tracker.dto;

import jakarta.validation.constraints.NotBlank;

public record ApplicationDetailsRequest(
        @NotBlank String company,
        @NotBlank String title,
        String url,
        String location,
        String experience,
        String jobType
) {
}
