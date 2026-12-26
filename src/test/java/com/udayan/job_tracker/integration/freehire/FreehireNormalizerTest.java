package com.udayan.job_tracker.integration.freehire;

import com.udayan.job_tracker.dto.NormalizedListing;
import com.udayan.job_tracker.model.EmploymentType;
import com.udayan.job_tracker.model.WorkMode;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class FreehireNormalizerTest {

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void mapsFieldsFromAFullPosting() throws Exception {
        JsonNode job = mapper.readTree("""
                {
                  "public_slug": "java-developer-acme-abc123",
                  "title": "Java Developer",
                  "company": "Acme Ltd",
                  "location": "Pune, India",
                  "cities": ["Pune"],
                  "work_mode": "hybrid",
                  "employment_type": "full_time",
                  "apply_url": "https://freehire.me/api/v1/go/java-developer-acme-abc123",
                  "description": "<p>Build <b>APIs</b></p>",
                  "posted_at": "2026-12-20T11:44:19Z",
                  "closed_at": null,
                  "enrichment": { "experience_years_min": 4 }
                }
                """);

        NormalizedListing n = FreehireNormalizer.normalize(job).orElseThrow();

        assertThat(n.title()).isEqualTo("Java Developer");
        assertThat(n.company()).isEqualTo("Acme Ltd");
        assertThat(n.location()).isEqualTo("Pune, India");
        assertThat(n.workMode()).isEqualTo(WorkMode.HYBRID);
        assertThat(n.jobType()).isEqualTo(EmploymentType.FULL_TIME);
        assertThat(n.requiredExperienceMin()).isEqualTo(4);
        assertThat(n.descriptionSnippet()).isEqualTo("Build APIs");
        assertThat(n.url()).isEqualTo("https://freehire.me/api/v1/go/java-developer-acme-abc123");
        assertThat(n.postedAt()).isEqualTo(Instant.parse("2026-12-20T11:44:19Z"));
    }

    @Test
    void closedPostingsAreSkipped() throws Exception {
        JsonNode job = mapper.readTree("""
                {"title": "Java Developer", "company": "Acme",
                 "apply_url": "https://example.com/apply", "closed_at": "2026-12-01T00:00:00Z"}
                """);

        assertThat(FreehireNormalizer.normalize(job)).isEmpty();
    }

    @Test
    void postingsWithoutALinkAreSkipped() throws Exception {
        JsonNode job = mapper.readTree("""
                {"title": "Java Developer", "company": "Acme", "apply_url": "", "url": ""}
                """);

        assertThat(FreehireNormalizer.normalize(job)).isEmpty();
    }

    @Test
    void missingFieldsStayUnknownNotFailed() throws Exception {
        JsonNode job = mapper.readTree("""
                {"title": "Java Developer", "company": "Acme", "apply_url": "https://example.com/apply"}
                """);

        NormalizedListing n = FreehireNormalizer.normalize(job).orElseThrow();

        assertThat(n.workMode()).isNull();
        assertThat(n.jobType()).isNull();
        assertThat(n.requiredExperienceMin()).isNull();
        assertThat(n.postedAt()).isNull();
    }

    @Test
    void sameJobFromDifferentCasingAndPunctuationGetsTheSameKey() throws Exception {
        JsonNode first = mapper.readTree("""
                {"title": "Java Developer", "company": "Acme Ltd", "cities": ["Pune"],
                 "apply_url": "https://example.com/a"}
                """);
        JsonNode second = mapper.readTree("""
                {"title": "java developer", "company": "ACME LTD.", "location": "Pune, Maharashtra",
                 "apply_url": "https://example.com/b"}
                """);

        String firstKey = FreehireNormalizer.normalize(first).orElseThrow().dedupKey();
        String secondKey = FreehireNormalizer.normalize(second).orElseThrow().dedupKey();

        assertThat(firstKey).isEqualTo(secondKey);
        assertThat(firstKey).hasSize(64);
    }

    @Test
    void sameTitleInADifferentCityGetsADifferentKey() throws Exception {
        JsonNode pune = mapper.readTree("""
                {"title": "Java Developer", "company": "Acme", "cities": ["Pune"], "apply_url": "https://x"}
                """);
        JsonNode chennai = mapper.readTree("""
                {"title": "Java Developer", "company": "Acme", "cities": ["Chennai"], "apply_url": "https://x"}
                """);

        assertThat(FreehireNormalizer.normalize(pune).orElseThrow().dedupKey())
                .isNotEqualTo(FreehireNormalizer.normalize(chennai).orElseThrow().dedupKey());
    }

    @Test
    void savedFreehireResponseNormalizesWithoutErrors() throws Exception {
        JsonNode root = mapper.readTree(new ClassPathResource("json_responses/freehire.json").getInputStream());

        long normalized = 0;
        for (JsonNode job : root.path("data")) {
            Optional<NormalizedListing> n = FreehireNormalizer.normalize(job);
            if (n.isPresent()) {
                normalized++;
                assertThat(n.get().url()).startsWith("https://");
            }
        }

        assertThat(normalized).isPositive();
    }
}
