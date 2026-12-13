package com.udayan.job_tracker.tracking;

import com.udayan.job_tracker.domain.ApplicationStatus;

import java.time.LocalDate;

/** One cleaned row from the spreadsheet, ready to save. */
record ImportRow(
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
