package com.udayan.job_tracker.dto;

import com.udayan.job_tracker.model.ApplicationStatus;

import java.time.LocalDate;

/** One cleaned row from the spreadsheet, ready to save. */
public record ImportRow(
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
