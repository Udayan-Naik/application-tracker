package com.udayan.job_tracker.integration;

import com.udayan.job_tracker.dto.FeedQuery;
import com.udayan.job_tracker.dto.FetchedItem;
import com.udayan.job_tracker.model.FeedSource;

import java.util.List;

public interface JobFeedClient {

    FeedSource source();

    /**
     * Fetches the jobs matching the query. Returns each job once, keyed by the source's own ID.
     * Throws on network or parse failure; the caller decides how to handle that.
     */
    List<FetchedItem> fetch(FeedQuery query);
}
