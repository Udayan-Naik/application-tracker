package com.udayan.job_tracker.web;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/** Matches the JSON the extension sends. Dates arrive as dd/MM/yyyy. */
public record ApplicationRequest(
        @NotBlank String company,
        @NotBlank String title,
        @NotBlank String url,
        String location,
        String experience,
        String jobType,
        @NotNull @JsonFormat(pattern = "dd/MM/yyyy") LocalDate date,
        @NotBlank String status
) {
}
