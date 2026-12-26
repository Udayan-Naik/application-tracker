package com.udayan.job_tracker.dto;

import java.util.List;

/**
 * What the feed asks each source for, built from Settings at the start of a run.
 * Each source translates these values into its own query parameters.
 *
 * @param skills           profile skills; a job matching any one of them is kept
 * @param workModes        names from WorkMode (REMOTE, HYBRID, ON_SITE)
 * @param employmentTypes  names from EmploymentType (FULL_TIME, CONTRACT)
 * @param yearsExperience  the candidate's years; jobs asking for more than this plus one are dropped
 */
public record FeedQuery(List<String> skills, List<String> workModes, List<String> employmentTypes,
                        int yearsExperience) {
}
