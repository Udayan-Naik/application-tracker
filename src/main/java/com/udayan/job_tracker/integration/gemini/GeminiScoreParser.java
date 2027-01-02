package com.udayan.job_tracker.integration.gemini;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Turns the model's answer into scores. Only fully valid entries are kept: an id that was not sent, a
 * duplicate id, or a fit outside 0 to 100 is dropped and logged with the reason. A reply that cannot be
 * parsed returns nothing, so every listing in it stays unscored and is tried again on the next run.
 */
@Component
public class GeminiScoreParser {

    private static final Logger log = LoggerFactory.getLogger(GeminiScoreParser.class);
    private static final int PREVIEW_LENGTH = 300;

    public record Fit(UUID id, int fit, String reason) {
    }

    private final ObjectMapper mapper;

    public GeminiScoreParser(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public Map<UUID, Fit> parse(String answer, Set<UUID> sentIds) {
        Map<UUID, Fit> valid = new HashMap<>();
        if (answer == null || answer.isBlank()) {
            log.warn("Model reply was empty; {} listing(s) left unscored", sentIds.size());
            return valid;
        }

        JsonNode array;
        try {
            array = mapper.readTree(stripCodeFence(answer));
        } catch (RuntimeException e) {
            log.warn("Model reply is not valid JSON; {} listing(s) left unscored. Reply starts with: {}",
                    sentIds.size(), preview(answer));
            return valid;
        }
        if (!array.isArray()) {
            log.warn("Model reply is JSON but not an array; {} listing(s) left unscored. Reply starts with: {}",
                    sentIds.size(), preview(answer));
            return valid;
        }

        Set<UUID> seen = new HashSet<>();
        for (JsonNode entry : array) {
            UUID id = parseId(entry.path("id"));
            if (id == null) {
                log.warn("Dropped a model entry with a missing or invalid id: {}", preview(entry.toString()));
                continue;
            }
            if (!sentIds.contains(id)) {
                log.warn("Dropped a model entry for an id that was not sent: {}", id);
                continue;
            }
            if (!seen.add(id)) {
                log.warn("Dropped a duplicate model entry for id {}", id);
                continue;
            }
            JsonNode fitNode = entry.path("fit");
            if (!fitNode.isNumber()) {
                log.warn("Dropped entry for id {}: fit is not a number ({})", id, preview(fitNode.toString()));
                continue;
            }
            int fit = fitNode.asInt();
            if (fit < 0 || fit > 100) {
                log.warn("Dropped entry for id {}: fit {} is outside 0 to 100", id, fit);
                continue;
            }
            String reason = entry.path("reason").asString("").trim();
            valid.put(id, new Fit(id, fit, reason));
        }
        if (valid.size() < sentIds.size()) {
            log.info("Kept {} of {} model score(s)", valid.size(), sentIds.size());
        }
        return valid;
    }

    /** Some models wrap JSON in a Markdown fence (```json ... ```). Remove it before parsing. */
    static String stripCodeFence(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            trimmed = firstNewline < 0 ? "" : trimmed.substring(firstNewline + 1);
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    private static String preview(String text) {
        String oneLine = text.replaceAll("\\s+", " ").trim();
        return oneLine.length() <= PREVIEW_LENGTH ? oneLine : oneLine.substring(0, PREVIEW_LENGTH) + "...";
    }

    private static UUID parseId(JsonNode node) {
        if (!node.isString()) {
            return null;
        }
        try {
            return UUID.fromString(node.asString());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
