package com.udayan.job_tracker.controller;

import com.udayan.job_tracker.model.Profile;
import com.udayan.job_tracker.model.SearchPreferences;
import com.udayan.job_tracker.model.SkillCatalog;
import com.udayan.job_tracker.service.PreferencesService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping
public class PreferencesController {

    private static final String TIME_OF_DAY = "([01]\\d|2[0-3]):[0-5]\\d";

    private final PreferencesService service;

    public PreferencesController(PreferencesService service) {
        this.service = service;
    }

    @GetMapping("/skills")
    public List<SkillResponse> getSkills() {
        return service.getSkillCatalog().stream().map(SkillResponse::from).toList();
    }

    public record SkillResponse(String tag, String label, String category) {

        static SkillResponse from(SkillCatalog s) {
            return new SkillResponse(s.getTag(), s.getLabel(), s.getCategory());
        }
    }

    @GetMapping("/profile")
    public ProfileResponse getProfile() {
        return ProfileResponse.from(service.getProfile());
    }

    @PutMapping("/profile")
    public ProfileResponse updateProfile(@Valid @RequestBody ProfileRequest req) {
        return ProfileResponse.from(service.updateProfile(
                req.skills(),
                req.yearsExperience(),
                req.mustHaveKeywords(),
                req.excludedKeywords(),
                req.targetTitles()));
    }

    @GetMapping("/search-preferences")
    public SearchPreferencesResponse getSearchPreferences() {
        return SearchPreferencesResponse.from(service.getSearchPreferences());
    }

    @PutMapping("/search-preferences")
    public SearchPreferencesResponse updateSearchPreferences(@Valid @RequestBody SearchPreferencesRequest req) {
        return SearchPreferencesResponse.from(service.updateSearchPreferences(
                req.workModes(),
                req.jobTypes(),
                req.locations(),
                req.sources(),
                req.dailyLimit(),
                req.minScore(),
                req.runTimes()));
    }

    public record ProfileRequest(
            @NotNull @Size(max = 50) List<String> skills,
            @Min(0) @Max(50) int yearsExperience,
            @NotNull @Size(max = 50) List<String> mustHaveKeywords,
            @NotNull @Size(max = 50) List<String> excludedKeywords,
            @NotNull @Size(max = 50) List<String> targetTitles) {
    }

    public record ProfileResponse(
            List<String> skills,
            int yearsExperience,
            List<String> mustHaveKeywords,
            List<String> excludedKeywords,
            List<String> targetTitles,
            Instant updatedAt) {

        static ProfileResponse from(Profile p) {
            return new ProfileResponse(
                    List.of(p.getSkills()),
                    p.getYearsExperience(),
                    List.of(p.getMustHaveKeywords()),
                    List.of(p.getExcludedKeywords()),
                    List.of(p.getTargetTitles()),
                    p.getUpdatedAt());
        }
    }

    public record SearchPreferencesRequest(
            @NotNull @Size(max = 3) List<String> workModes,
            @NotNull @Size(max = 2) List<String> jobTypes,
            @NotNull @Size(max = 50) List<String> locations,
            @NotNull @Size(max = 2) List<String> sources,
            @Min(1) @Max(50) int dailyLimit,
            @Min(0) @Max(100) int minScore,
            @NotNull @Size(min = 1, max = 6) List<@Pattern(regexp = TIME_OF_DAY, message = "must be HH:mm") String> runTimes) {
    }

    public record SearchPreferencesResponse(
            List<String> workModes,
            List<String> jobTypes,
            List<String> locations,
            List<String> sources,
            int dailyLimit,
            int minScore,
            List<String> runTimes,
            Instant updatedAt) {

        static SearchPreferencesResponse from(SearchPreferences p) {
            return new SearchPreferencesResponse(
                    List.of(p.getWorkModes()),
                    List.of(p.getJobTypes()),
                    List.of(p.getLocations()),
                    List.of(p.getSources()),
                    p.getDailyLimit(),
                    p.getMinScore(),
                    List.of(p.getRunTimes()),
                    p.getUpdatedAt());
        }
    }
}
