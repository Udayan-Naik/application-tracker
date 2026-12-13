package com.udayan.job_tracker.parsing;

/**
 * The shape the model is asked to return. Spring AI maps the model's JSON onto this record.
 * Every field may be null; OllamaJobParser checks each one before it is used.
 */
public record ModelAnswer(
        String company,
        String title,
        String location,
        String date,
        String experience,
        String jobType
) {
}
