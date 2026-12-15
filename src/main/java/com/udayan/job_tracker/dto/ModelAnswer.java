package com.udayan.job_tracker.dto;

/**
 * The shape the model is asked to return. Spring AI maps the model's JSON onto this record.
 * Every field may be null; OllamaJobParser checks each one before it is used.
 */
public record ModelAnswer(
        String company,
        String title,
        String location,
        String experience,
        String jobType
) {
}
