package com.udayan.job_tracker.service;

import com.udayan.job_tracker.dto.FeedQuery;
import com.udayan.job_tracker.dto.FetchedItem;
import com.udayan.job_tracker.integration.JobFeedClient;
import com.udayan.job_tracker.model.FeedSource;
import com.udayan.job_tracker.model.Profile;
import com.udayan.job_tracker.model.RawListing;
import com.udayan.job_tracker.model.SearchPreferences;
import com.udayan.job_tracker.repository.RawListingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Step 1 of the daily run. Reads the current profile and preferences, asks each enabled source
 * for matching jobs, and saves the new ones as NEW raw rows. A failing source is recorded and
 * skipped, so the other sources still run.
 */
@Service
public class FeedFetcher {

    private static final Logger log = LoggerFactory.getLogger(FeedFetcher.class);

    private final PreferencesService preferences;
    private final RawListingRepository rawListings;
    private final Map<FeedSource, JobFeedClient> clients;

    public FeedFetcher(PreferencesService preferences, RawListingRepository rawListings,
                       List<JobFeedClient> clientList) {
        this.preferences = preferences;
        this.rawListings = rawListings;
        this.clients = clientList.stream().collect(Collectors.toMap(JobFeedClient::source, c -> c));
    }

    public FetchSummary fetchAll() {
        Profile profile = preferences.getProfile();
        SearchPreferences prefs = preferences.getSearchPreferences();

        Map<String, Integer> fetched = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();
        List<String> skills = Arrays.stream(profile.getSkills())
                .filter(skill -> !skill.isBlank())
                .toList();

        if (skills.isEmpty()) {
            errors.put("ALL", "Add at least one skill in Settings.");
            return new FetchSummary(fetched, errors, 0);
        }

        FeedQuery query = new FeedQuery(
                skills,
                Arrays.asList(prefs.getWorkModes()),
                Arrays.asList(prefs.getJobTypes()),
                profile.getYearsExperience());

        int stored = 0;
        for (String name : prefs.getSources()) {
            FeedSource source;
            try {
                source = FeedSource.valueOf(name);
            } catch (IllegalArgumentException e) {
                errors.put(name, "Unknown source");
                continue;
            }

            JobFeedClient client = clients.get(source);
            if (client == null) {
                errors.put(name, "Source not available yet");
                continue;
            }

            try {
                List<FetchedItem> items = client.fetch(query);
                fetched.put(name, items.size());
                stored += storeNew(source, items);
            } catch (RuntimeException e) {
                log.warn("Fetch from {} failed", name, e);
                errors.put(name, e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
            }
        }
        return new FetchSummary(fetched, errors, stored);
    }

    /** Saves items not seen before. The unique (source, source job ID) pair stops repeats. */
    private int storeNew(FeedSource source, List<FetchedItem> items) {
        Instant now = Instant.now();
        int count = 0;
        for (FetchedItem item : items) {
            if (rawListings.existsBySourceNameAndSourceJobId(source, item.sourceJobId())) {
                continue;
            }
            rawListings.save(new RawListing(source, item.sourceJobId(), item.rawJson(), now));
            count++;
        }
        return count;
    }

    /** Per-source counts for one run: how many were fetched, which failed, and how many were new. */
    public record FetchSummary(Map<String, Integer> fetchedBySource, Map<String, String> errorsBySource, int newRawRows) {
    }
}
