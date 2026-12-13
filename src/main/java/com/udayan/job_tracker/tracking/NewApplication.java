package com.udayan.job_tracker.tracking;

import com.udayan.job_tracker.domain.ApplicationStatus;

import java.time.LocalDate;

/** Input for logging a job from the extension, independent of HTTP. */
public record NewApplication(
        String company,
        String title,
        String url,
        String location,
        String experience,
        String jobType,
        LocalDate appliedOn,
        ApplicationStatus status
) {
}
