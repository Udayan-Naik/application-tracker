package com.udayan.job_tracker.service;

import com.udayan.job_tracker.model.EmploymentType;
import com.udayan.job_tracker.model.FeedSource;
import com.udayan.job_tracker.model.WorkMode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PreferencesServiceTest {

    // cleanList

    @Test
    void cleanListTrimsCollapsesSpacesAndDropsBlanks() {
        String[] result = PreferencesService.cleanList(
                List.of("  Spring   Boot ", "", "   ", "Java"), "skills");

        assertThat(result).containsExactly("Spring Boot", "Java");
    }

    @Test
    void cleanListRemovesDuplicatesIgnoringCaseAndKeepsFirstSpelling() {
        String[] result = PreferencesService.cleanList(
                List.of("Java", "java", "JAVA", "PostgreSQL"), "skills");

        assertThat(result).containsExactly("Java", "PostgreSQL");
    }

    @Test
    void cleanListTreatsNullAsEmpty() {
        assertThat(PreferencesService.cleanList(null, "skills")).isEmpty();
    }

    @Test
    void cleanListRejectsItemLongerThan100Characters() {
        String tooLong = "x".repeat(101);

        assertThatThrownBy(() -> PreferencesService.cleanList(List.of(tooLong), "skills"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void cleanListAccepts100CharacterItem() {
        String exactly100 = "x".repeat(100);

        assertThat(PreferencesService.cleanList(List.of(exactly100), "skills"))
                .containsExactly(exactly100);
    }

    @Test
    void cleanListRejectsMoreThan50Items() {
        List<String> items = new ArrayList<>();
        for (int i = 0; i < 51; i++) {
            items.add("skill" + i);
        }

        assertThatThrownBy(() -> PreferencesService.cleanList(items, "skills"))
                .isInstanceOf(ResponseStatusException.class);
    }

    // enumList

    @Test
    void enumListNormalizesCaseToEnumNames() {
        String[] result = PreferencesService.enumList(
                List.of("remote", "On_Site"), WorkMode.class, "workModes");

        assertThat(result).containsExactly("REMOTE", "ON_SITE");
    }

    @Test
    void enumListRemovesDuplicates() {
        String[] result = PreferencesService.enumList(
                List.of("FULL_TIME", "full_time"), EmploymentType.class, "jobTypes");

        assertThat(result).containsExactly("FULL_TIME");
    }

    @Test
    void enumListRejectsUnknownValue() {
        assertThatThrownBy(() -> PreferencesService.enumList(
                List.of("ADZUNA2"), FeedSource.class, "sources"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void enumListTreatsNullAsEmpty() {
        assertThat(PreferencesService.enumList(null, FeedSource.class, "sources")).isEmpty();
    }

    // skillTagList

    @Test
    void skillTagListAcceptsCatalogTagsAndLowercases() {
        Set<String> catalog = Set.of("java", "csharp");

        assertThat(PreferencesService.skillTagList(List.of("Java", " csharp "), catalog))
                .containsExactly("java", "csharp");
    }

    @Test
    void skillTagListRejectsSkillNotInCatalog() {
        Set<String> catalog = Set.of("java");

        assertThatThrownBy(() -> PreferencesService.skillTagList(List.of("Spring Boot"), catalog))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(e -> assertThat(((ResponseStatusException) e).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void skillTagListRemovesDuplicatesAndDropsBlanks() {
        Set<String> catalog = Set.of("java");

        assertThat(PreferencesService.skillTagList(List.of("java", "JAVA", "  "), catalog))
                .containsExactly("java");
    }

    // runTimeList

    @Test
    void runTimeListSortsAndRemovesDuplicates() {
        String[] result = PreferencesService.runTimeList(List.of("19:00", "07:00", "07:00"));

        assertThat(result).containsExactly("07:00", "19:00");
    }

    @Test
    void runTimeListTrimsWhitespace() {
        assertThat(PreferencesService.runTimeList(List.of(" 07:00 "))).containsExactly("07:00");
    }

    @Test
    void runTimeListRejectsEmptyList() {
        assertThatThrownBy(() -> PreferencesService.runTimeList(List.of()))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void runTimeListRejectsNull() {
        assertThatThrownBy(() -> PreferencesService.runTimeList(null))
                .isInstanceOf(ResponseStatusException.class);
    }
}
