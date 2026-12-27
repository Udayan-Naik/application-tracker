package com.udayan.job_tracker.integration.freehire;

import com.udayan.job_tracker.dto.NormalizedListing;
import com.udayan.job_tracker.model.EmploymentType;
import com.udayan.job_tracker.model.WorkMode;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Maps one freehire job to a NormalizedListing. Missing fields stay null (unknown, not a mismatch).
 * Closed postings and postings without a title, company or link are skipped.
 */
public final class FreehireNormalizer {

    static final int SNIPPET_LENGTH = 1000;

    private FreehireNormalizer() {
    }

    public static Optional<NormalizedListing> normalize(JsonNode job) {
        if (text(job, "closed_at") != null) {
            return Optional.empty();
        }
        String title = text(job, "title");
        String company = text(job, "company");
        String url = firstNonNull(text(job, "apply_url"), text(job, "url"));
        if (title == null || company == null || url == null) {
            return Optional.empty();
        }

        String location = text(job, "location");
        String city = firstCity(job, location);

        return Optional.of(new NormalizedListing(
                dedupKey(company, title, city),
                title,
                company,
                location,
                workMode(job),
                jobType(job),
                experienceMin(job),
                snippet(text(job, "description")),
                url,
                instantOrNull(text(job, "posted_at"))));
    }

    /** Same job from two sources gets the same key: normalized company, title and city. */
    static String dedupKey(String company, String title, String city) {
        String raw = norm(company) + "|" + norm(title) + "|" + norm(city);
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    static String norm(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }

    static String snippet(String html) {
        if (html == null) {
            return null;
        }
        String plain = html.replaceAll("<[^>]+>", " ")
                .replace("&nbsp;", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return plain.length() <= SNIPPET_LENGTH ? plain : plain.substring(0, SNIPPET_LENGTH);
    }

    static WorkMode workMode(JsonNode job) {
        String mode = text(job, "work_mode");
        if (mode != null) {
            WorkMode parsed = switch (mode.toLowerCase(Locale.ROOT).replace('-', '_')) {
                case "remote" -> WorkMode.REMOTE;
                case "hybrid" -> WorkMode.HYBRID;
                case "on_site", "onsite" -> WorkMode.ON_SITE;
                default -> null;
            };
            if (parsed != null) {
                return parsed;
            }
        }
        return job.path("remote").asBoolean(false) ? WorkMode.REMOTE : null;
    }

    static EmploymentType jobType(JsonNode job) {
        String type = text(job, "employment_type");
        if (type == null) {
            type = text(job.path("enrichment"), "employment_type");
        }
        if (type == null) {
            return null;
        }
        return switch (type.toLowerCase(Locale.ROOT).replace('-', '_')) {
            case "full_time" -> EmploymentType.FULL_TIME;
            case "contract" -> EmploymentType.CONTRACT;
            default -> null;
        };
    }

    /** The posting's skill tags, trimmed and without blanks. */
    public static List<String> skills(JsonNode job) {
        List<String> out = new ArrayList<>();
        job.path("skills").forEach(node -> {
            String skill = node.asString("").trim();
            if (!skill.isEmpty()) {
                out.add(skill);
            }
        });
        return out;
    }

    static Integer experienceMin(JsonNode job) {
        JsonNode value = job.path("enrichment").path("experience_years_min");
        return value.isNumber() ? value.asInt() : null;
    }

    static String firstCity(JsonNode job, String location) {
        JsonNode cities = job.path("cities");
        if (cities.isArray() && cities.size() > 0) {
            String city = cities.get(0).asString("").trim();
            if (!city.isEmpty()) {
                return city;
            }
        }
        return location == null ? "" : location.split(",")[0].trim();
    }

    static Instant instantOrNull(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** Returns the field as trimmed text, or null when it is missing, null or blank. */
    static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        String text = value.asString("").trim();
        return text.isEmpty() ? null : text;
    }

    private static String firstNonNull(String a, String b) {
        return a != null ? a : b;
    }
}
