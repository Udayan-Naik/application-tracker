package com.udayan.job_tracker.integration.freehire;

import com.udayan.job_tracker.dto.FeedQuery;
import com.udayan.job_tracker.dto.FetchedItem;
import com.udayan.job_tracker.model.FeedSource;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class FreehireClientTest {

    private static final FeedQuery QUERY = new FeedQuery(
            List.of("Java", "Spring Boot", "Postgres"),
            List.of("REMOTE", "ON_SITE"),
            List.of("FULL_TIME"),
            4);

    /** A search response with the given job slugs and a total count, in the same shape the API returns. */
    private static String page(int total, String... slugs) {
        StringBuilder data = new StringBuilder();
        for (String slug : slugs) {
            if (!data.isEmpty()) {
                data.append(',');
            }
            data.append("{\"public_slug\":\"").append(slug).append("\",\"title\":\"Java Developer\"}");
        }
        return "{\"data\":[" + data + "],\"meta\":{\"total\":" + total + ",\"limit\":100,\"offset\":0}}";
    }

    @Test
    void sendsSettingsAsFiltersOnTheAgentEndpoint() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        FreehireClient client = new FreehireClient(builder, "https://freehire.me", "", 1);

        server.expect(once(), requestTo(containsString("/api/v1/agent/jobs/search")))
                .andExpect(requestTo(containsString("skills=java,spring,postgresql")))
                .andExpect(requestTo(containsString("work_mode=remote,onsite")))
                .andExpect(requestTo(containsString("employment_type=full_time")))
                .andExpect(requestTo(containsString("experience_years_max=5")))
                .andExpect(requestTo(containsString("countries=in")))
                .andExpect(requestTo(containsString("category=software_engineering")))
                .andRespond(withSuccess(page(1, "job-a"), MediaType.APPLICATION_JSON));

        client.fetch(QUERY);
        server.verify();
    }

    @Test
    void readsPagesUntilTheTotalIsReachedAndDropsDuplicates() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        FreehireClient client = new FreehireClient(builder, "https://freehire.me", "", 5);

        server.expect(once(), requestTo(containsString("offset=0")))
                .andRespond(withSuccess(page(150, "job-a", "job-b"), MediaType.APPLICATION_JSON));
        server.expect(once(), requestTo(containsString("offset=100")))
                .andRespond(withSuccess(page(150, "job-c", "job-a"), MediaType.APPLICATION_JSON));

        List<FetchedItem> items = client.fetch(QUERY);

        assertThat(items).extracting(FetchedItem::sourceJobId).containsExactly("job-a", "job-b", "job-c");
        assertThat(items.get(0).rawJson()).contains("\"public_slug\":\"job-a\"");
        server.verify();
    }

    @Test
    void stopsAtTheConfiguredPageLimitEvenIfMoreResultsExist() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        FreehireClient client = new FreehireClient(builder, "https://freehire.me", "", 1);

        server.expect(once(), requestTo(containsString("offset=0")))
                .andRespond(withSuccess(page(31036, "job-a", "job-b"), MediaType.APPLICATION_JSON));

        assertThat(client.fetch(QUERY)).hasSize(2);
        server.verify();
    }

    @Test
    void emptyResultsReturnNothing() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        FreehireClient client = new FreehireClient(builder, "https://freehire.me", "", 3);

        server.expect(once(), requestTo(containsString("offset=0")))
                .andRespond(withSuccess("{\"data\":[],\"meta\":{\"total\":0}}", MediaType.APPLICATION_JSON));

        assertThat(client.fetch(QUERY)).isEmpty();
        server.verify();
    }

    @Test
    void keepsFullDescriptionsFromTheSavedAgentResponse() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        FreehireClient client = new FreehireClient(builder, "https://freehire.me", "", 1);

        server.expect(once(), requestTo(containsString("offset=0")))
                .andRespond(withSuccess(new ClassPathResource("json_responses/agent_response.json"),
                        MediaType.APPLICATION_JSON));

        List<FetchedItem> items = client.fetch(QUERY);

        assertThat(items).hasSize(100);
        assertThat(items).allMatch(item -> item.rawJson().contains("\"description\""));
        assertThat(items).anyMatch(item -> item.rawJson().length() > 5000);
        assertThat(client.source()).isEqualTo(FeedSource.FREEHIRE);
        server.verify();
    }

    @Test
    void mapsSettingNamesToFreehireValues() {
        assertThat(FreehireClient.skillTag("Spring Boot")).isEqualTo("spring");
        assertThat(FreehireClient.skillTag("Postgres")).isEqualTo("postgresql");
        assertThat(FreehireClient.skillTag("Node JS")).isEqualTo("node-js");
        assertThat(FreehireClient.workModeParam("ON_SITE")).isEqualTo("onsite");
        assertThat(FreehireClient.employmentParam("CONTRACT")).isEqualTo("contract");
    }
}
