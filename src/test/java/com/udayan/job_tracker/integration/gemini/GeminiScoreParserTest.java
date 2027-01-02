package com.udayan.job_tracker.integration.gemini;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class GeminiScoreParserTest {

    private final GeminiScoreParser parser = new GeminiScoreParser(new ObjectMapper());
    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final Set<UUID> sent = Set.of(a, b);

    @Test
    void keepsValidEntries() {
        String answer = """
                [{"id":"%s","fit":80,"reason":"Strong Spring match"},
                 {"id":"%s","fit":10,"reason":"Wrong stack"}]
                """.formatted(a, b);

        Map<UUID, GeminiScoreParser.Fit> fits = parser.parse(answer, sent);

        assertThat(fits).hasSize(2);
        assertThat(fits.get(a).fit()).isEqualTo(80);
        assertThat(fits.get(b).reason()).isEqualTo("Wrong stack");
    }

    @Test
    void dropsIdsThatWereNotSent() {
        String answer = "[{\"id\":\"%s\",\"fit\":50,\"reason\":\"x\"}]".formatted(UUID.randomUUID());
        assertThat(parser.parse(answer, sent)).isEmpty();
    }

    @Test
    void dropsDuplicateIdsAndOutOfRangeFits() {
        String answer = """
                [{"id":"%s","fit":50,"reason":"first"},
                 {"id":"%s","fit":60,"reason":"duplicate"},
                 {"id":"%s","fit":140,"reason":"too high"}]
                """.formatted(a, a, b);

        Map<UUID, GeminiScoreParser.Fit> fits = parser.parse(answer, sent);

        assertThat(fits).containsOnlyKeys(a);
        assertThat(fits.get(a).reason()).isEqualTo("first");
    }

    @Test
    void acceptsJsonWrappedInCodeFence() {
        String answer = "```json\n[{\"id\":\"%s\",\"fit\":10,\"reason\":\"No overlap\"}]\n```".formatted(a);

        Map<UUID, GeminiScoreParser.Fit> fits = parser.parse(answer, sent);

        assertThat(fits).containsOnlyKeys(a);
        assertThat(fits.get(a).fit()).isEqualTo(10);
    }

    @Test
    void malformedAnswerReturnsNothing() {
        assertThat(parser.parse("not json at all", sent)).isEmpty();
        assertThat(parser.parse("{\"id\":\"x\"}", sent)).isEmpty();
    }
}
