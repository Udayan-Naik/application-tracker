package com.udayan.job_tracker.service.parsing;

import com.udayan.job_tracker.dto.ParsedJob;
import com.udayan.job_tracker.exception.ParsingUnavailableException;

/** Extracts job fields from the text of a job posting page. */
public interface JobPageParser {

    /**
     * @param url      the page's address, kept as given (the model is not asked to return it)
     * @param pageText cleaned text of the visible page
     * @throws ParsingUnavailableException if the parser can't produce a result right now
     */
    ParsedJob parse(String url, String pageText);
}
