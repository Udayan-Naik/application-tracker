package com.udayan.job_tracker.service;

import com.udayan.job_tracker.model.SkillCatalog;
import com.udayan.job_tracker.repository.SkillCatalogRepository;
import com.udayan.job_tracker.model.EmploymentType;
import com.udayan.job_tracker.model.FeedSource;
import com.udayan.job_tracker.model.Profile;
import com.udayan.job_tracker.model.SearchPreferences;
import com.udayan.job_tracker.model.WorkMode;
import com.udayan.job_tracker.repository.ProfileRepository;
import com.udayan.job_tracker.repository.SearchPreferencesRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Reads and updates the profile and search preferences. Both are single rows seeded by V3. */
@Service
public class PreferencesService {

    private static final int MAX_ITEMS = 50;
    private static final int MAX_ITEM_LENGTH = 100;

    private final ProfileRepository profiles;
    private final SearchPreferencesRepository searchPreferences;
    private final SkillCatalogRepository skillCatalog;

    public PreferencesService(ProfileRepository profiles, SearchPreferencesRepository searchPreferences,
                              SkillCatalogRepository skillCatalog) {
        this.profiles = profiles;
        this.searchPreferences = searchPreferences;
        this.skillCatalog = skillCatalog;
    }

    @Transactional(readOnly = true)
    public List<SkillCatalog> getSkillCatalog() {
        return skillCatalog.findAllByOrderBySortOrderAsc();
    }

    @Transactional(readOnly = true)
    public Profile getProfile() {
        return profiles.findById(Profile.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("profile row missing; V3 migration should seed it"));
    }

    @Transactional
    public Profile updateProfile(List<String> skills, int yearsExperience, List<String> mustHaveKeywords,
                                 List<String> excludedKeywords, List<String> targetTitles) {
        Profile profile = getProfile();
        Set<String> catalogTags = new HashSet<>();
        for (SkillCatalog skill : getSkillCatalog()) {
            catalogTags.add(skill.getTag());
        }
        profile.update(
                skillTagList(skills, catalogTags),
                yearsExperience,
                cleanList(mustHaveKeywords, "mustHaveKeywords"),
                cleanList(excludedKeywords, "excludedKeywords"),
                cleanList(targetTitles, "targetTitles"),
                Instant.now());
        return profiles.save(profile);
    }

    @Transactional(readOnly = true)
    public SearchPreferences getSearchPreferences() {
        return searchPreferences.findById(SearchPreferences.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("search_preferences row missing; V3 migration should seed it"));
    }

    @Transactional
    public SearchPreferences updateSearchPreferences(List<String> workModes, List<String> jobTypes,
                                                     List<String> locations, List<String> sources,
                                                     int dailyLimit, int minScore, List<String> runTimes) {
        SearchPreferences prefs = getSearchPreferences();
        prefs.update(
                enumList(workModes, WorkMode.class, "workModes"),
                enumList(jobTypes, EmploymentType.class, "jobTypes"),
                cleanList(locations, "locations"),
                enumList(sources, FeedSource.class, "sources"),
                dailyLimit,
                minScore,
                runTimeList(runTimes),
                Instant.now());
        return searchPreferences.save(prefs);
    }

    /**
     * Accepts only tags that exist in the skill catalog. Input is trimmed and lowercased, and duplicates are
     * removed. Anything else is rejected with a 400 so free text cannot reach the database.
     */
    static String[] skillTagList(List<String> values, Set<String> catalogTags) {
        if (values == null) {
            return new String[0];
        }
        Set<String> result = new java.util.LinkedHashSet<>();
        for (String raw : values) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String tag = raw.trim().toLowerCase(Locale.ROOT);
            if (!catalogTags.contains(tag)) {
                throw badRequest("skills has unknown skill: " + raw);
            }
            result.add(tag);
        }
        if (result.size() > MAX_ITEMS) {
            throw badRequest("skills can have at most " + MAX_ITEMS + " items");
        }
        return result.toArray(new String[0]);
    }

    /**
     * Trims values, drops blanks, removes duplicates ignoring case (keeping the first spelling),
     * and enforces the size limits.
     */
    static String[] cleanList(List<String> values, String field) {
        if (values == null) {
            return new String[0];
        }
        Map<String, String> unique = new LinkedHashMap<>();
        for (String raw : values) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String value = raw.trim().replaceAll("\\s+", " ");
            if (value.length() > MAX_ITEM_LENGTH) {
                throw badRequest(field + " items must be at most " + MAX_ITEM_LENGTH + " characters");
            }
            unique.putIfAbsent(value.toLowerCase(Locale.ROOT), value);
        }
        if (unique.size() > MAX_ITEMS) {
            throw badRequest(field + " can have at most " + MAX_ITEMS + " items");
        }
        return unique.values().toArray(new String[0]);
    }

    /** Converts names like "REMOTE" to the enum, rejecting anything the feed does not support. */
    static <E extends Enum<E>> String[] enumList(List<String> values, Class<E> type, String field) {
        if (values == null) {
            return new String[0];
        }
        return Arrays.stream(cleanList(values, field))
                .map(value -> {
                    try {
                        return Enum.valueOf(type, value.toUpperCase(Locale.ROOT)).name();
                    } catch (IllegalArgumentException e) {
                        throw badRequest(field + " has unsupported value: " + value);
                    }
                })
                .distinct()
                .toArray(String[]::new);
    }

    static String[] runTimeList(List<String> runTimes) {
        if (runTimes == null || runTimes.isEmpty()) {
            throw badRequest("runTimes must have at least one time");
        }
        return runTimes.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .distinct()
                .sorted()
                .toArray(String[]::new);
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
