package com.udayan.job_tracker.dto;

/** A raw job as the source returned it. The JSON is stored as-is so it can be re-processed later. */
public record FetchedItem(String sourceJobId, String rawJson) {
}
