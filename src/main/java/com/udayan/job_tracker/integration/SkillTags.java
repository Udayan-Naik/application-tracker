package com.udayan.job_tracker.integration;

import java.util.Locale;
import java.util.Map;

/**
 * Single source of truth for turning a skill into a freehire tag. Used for the freehire search request
 * and for matching listing skills against the profile, so the two never drift apart.
 */
public final class SkillTags {

    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("spring boot", "spring"),
            Map.entry("postgres", "postgresql"),
            Map.entry("node js", "nodejs"),
            Map.entry("node.js", "nodejs"),
            Map.entry("c#", "csharp"),
            Map.entry("c++", "cpp"),
            Map.entry(".net", "dotnet"),
            Map.entry("ci/cd", "ci-cd"));

    private SkillTags() {
    }

    /** Lowercase, collapse spaces, apply aliases, then join words with hyphens. */
    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        s = ALIASES.getOrDefault(s, s);
        return s.replace(' ', '-');
    }
}
