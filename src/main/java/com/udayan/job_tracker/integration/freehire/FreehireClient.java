package com.udayan.job_tracker.integration.freehire;

import com.udayan.job_tracker.dto.FeedQuery;
import com.udayan.job_tracker.dto.FetchedItem;
import com.udayan.job_tracker.integration.JobFeedClient;
import com.udayan.job_tracker.model.FeedSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class FreehireClient implements JobFeedClient {

    private static final String SEARCH_PATH = "/api/v1/agent/jobs/search";
    private static final int PAGE_SIZE = 100;
    private static final long PAGE_PAUSE_MILLIS = 600;

    private static final Map<String, String> FIXED_PARAMS = Map.of(
            "countries", "in",
            "category", "software_engineering",
            "seniority", "junior,middle,senior,lead,staff,principal",
            "seniority_include_unspecified", "true",
            "reality", "fresh,likely-evergreen",
            "experience_include_unspecified", "true",
            "sort", "posted_at",
            "order", "desc");

    private static final Map<String, String> SKILL_ALIASES = Map.of(
            "spring boot", "spring",
            "postgres", "postgresql");

    private final RestClient restClient;
    private final int maxPages;

    public FreehireClient(RestClient.Builder builder,
                          @Value("${jobtracker.sources.freehire.base-url:https://freehire.me}") String baseUrl,
                          @Value("${jobtracker.sources.freehire.api-key:}") String apiKey,
                          @Value("${jobtracker.sources.freehire.max-pages:5}") int maxPages) {
        RestClient.Builder configured = builder.baseUrl(baseUrl);
        if (!apiKey.isBlank()) {
            configured.defaultHeader("Authorization", "Bearer " + apiKey);
        }
        this.restClient = configured.build();
        this.maxPages = maxPages;
    }

    @Override
    public FeedSource source() {
        return FeedSource.FREEHIRE;
    }

    @Override
    public List<FetchedItem> fetch(FeedQuery query) {
        Map<String, FetchedItem> bySlug = new LinkedHashMap<>();

        for (int page = 0; page < maxPages; page++) {
            int offset = page * PAGE_SIZE;
            if (page > 0) {
                pause();
            }
            JsonNode body = search(query, offset);
            if (body == null) {
                break;
            }
            JsonNode data = body.path("data");
            for (JsonNode job : data) {
                String slug = job.path("public_slug").asString("");
                if (!slug.isBlank()) {
                    bySlug.putIfAbsent(slug, new FetchedItem(slug, job.toString()));
                }
            }
            int total = body.path("meta").path("total").asInt(0);
            if (data.size() == 0 || offset + PAGE_SIZE >= total) {
                break;
            }
        }
        return new ArrayList<>(bySlug.values());
    }

    private JsonNode search(FeedQuery query, int offset) {
        return restClient.get()
                .uri(uri -> {
                    uri.path(SEARCH_PATH)
                            .queryParam("limit", PAGE_SIZE)
                            .queryParam("offset", offset);
                    FIXED_PARAMS.forEach(uri::queryParam);
                    addSettingParams(uri, query);
                    return uri.build();
                })
                .retrieve()
                .body(JsonNode.class);
    }

    private static void addSettingParams(org.springframework.web.util.UriBuilder uri, FeedQuery query) {
        List<String> skills = query.skills().stream().map(FreehireClient::skillTag).distinct().toList();
        if (!skills.isEmpty()) {
            uri.queryParam("skills", String.join(",", skills));
        }
        List<String> workModes = query.workModes().stream().map(FreehireClient::workModeParam).toList();
        if (!workModes.isEmpty()) {
            uri.queryParam("work_mode", String.join(",", workModes));
        }
        List<String> jobTypes = query.employmentTypes().stream().map(FreehireClient::employmentParam).toList();
        if (!jobTypes.isEmpty()) {
            uri.queryParam("employment_type", String.join(",", jobTypes));
        }
        // Jobs asking for more than your years plus one are dropped; jobs with no stated requirement are kept.
        uri.queryParam("experience_years_max", query.yearsExperience() + 1);
    }

    static String skillTag(String skill) {
        String key = skill.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        return SKILL_ALIASES.getOrDefault(key, key.replace(' ', '-'));
    }

    static String workModeParam(String mode) {
        return switch (mode) {
            case "REMOTE" -> "remote";
            case "HYBRID" -> "hybrid";
            case "ON_SITE" -> "onsite";
            default -> throw new IllegalArgumentException("Unknown work mode " + mode);
        };
    }

    static String employmentParam(String type) {
        return switch (type) {
            case "FULL_TIME" -> "full_time";
            case "CONTRACT" -> "contract";
            default -> throw new IllegalArgumentException("Unknown job type " + type);
        };
    }

    private static void pause() {
        try {
            Thread.sleep(PAGE_PAUSE_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting between freehire pages", e);
        }
    }
}
