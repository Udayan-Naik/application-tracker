package com.udayan.job_tracker.service;

import com.udayan.job_tracker.dto.ImportRow;
import com.udayan.job_tracker.model.ApplicationStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One-time import of Applications.csv into the database.
 * Runs only when jobtracker.import.applications-csv=true. Safe to re-run: existing jobs are skipped.
 */
@Component
@ConditionalOnProperty(prefix = "jobtracker.import", name = "applications-csv", havingValue = "true")
class ApplicationsCsvImporter implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(ApplicationsCsvImporter.class);

    private final CsvRowImporter rowImporter;

    @Value("classpath:Applications.csv")
    private Resource csv;

    ApplicationsCsvImporter(CsvRowImporter rowImporter) {
        this.rowImporter = rowImporter;
    }

    @Override
    public void run(String... args) throws Exception {
        List<List<String>> table = CsvParser.parse(csv.getContentAsString(StandardCharsets.UTF_8));

        int headerIdx = findHeaderRow(table);
        List<String> header = table.get(headerIdx);
        int companyCol = column(header, "Company");
        int titleCol = column(header, "Title");
        int appliedCol = column(header, "Applied On");
        int statusCol = column(header, "Status");
        int experienceCol = column(header, "Min Experience");
        int jobTypeCol = column(header, "Job type");
        int locationCol = column(header, "Location");

        int imported = 0;
        int alreadyExisted = 0;
        List<String> skipped = new ArrayList<>();

        for (int r = headerIdx + 1; r < table.size(); r++) {
            List<String> cells = table.get(r);
            String company = cell(cells, companyCol);
            String title = cell(cells, titleCol);
            if (company.isEmpty() && title.isEmpty()) {
                continue; // blank line
            }
            String where = "row " + (r + 1) + " (" + company + ")";

            try {
                // The link is in column H in most rows but column J in some, so find it by its http prefix.
                String url = null;
                int urlCol = -1;
                for (int i = 0; i < cells.size(); i++) {
                    if (cells.get(i).trim().startsWith("http")) {
                        url = cells.get(i).trim();
                        urlCol = i;
                        break;
                    }
                }
                String location = blankToNull(urlCol >= 0 ? cell(cells, urlCol + 1) : cell(cells, locationCol));

                if (company.isEmpty()) throw new IllegalArgumentException("missing company");
                if (title.isEmpty()) throw new IllegalArgumentException("missing position");

                ImportRow row = new ImportRow(
                        company,
                        title,
                        url,
                        location,
                        blankToNull(cell(cells, experienceCol)),
                        blankToNull(cell(cells, jobTypeCol)),
                        parseDate(cell(cells, appliedCol)),
                        ApplicationStatus.fromInput(cell(cells, statusCol)));

                if (rowImporter.save(row)) {
                    imported++;
                } else {
                    alreadyExisted++;
                }
            } catch (RuntimeException e) {
                skipped.add(where + ": " + e.getMessage());
            }
        }

        log.info("Applications CSV import: {} imported, {} already in database, {} skipped",
                imported, alreadyExisted, skipped.size());
        skipped.forEach(s -> log.warn("Skipped {}", s));
    }

    private static int findHeaderRow(List<List<String>> table) {
        for (int i = 0; i < table.size(); i++) {
            List<String> row = table.get(i);
            if (row.stream().anyMatch(c -> c.trim().equalsIgnoreCase("Company"))
                    && row.stream().anyMatch(c -> c.trim().equalsIgnoreCase("Title"))) {
                return i;
            }
        }
        throw new IllegalStateException("No header row with Company and Title found in Applications.csv");
    }

    private static int column(List<String> header, String name) {
        for (int i = 0; i < header.size(); i++) {
            if (header.get(i).trim().equalsIgnoreCase(name)) {
                return i;
            }
        }
        throw new IllegalStateException("Column not found: " + name);
    }

    private static String cell(List<String> cells, int index) {
        return index >= 0 && index < cells.size() ? cells.get(index).trim() : "";
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /**
     * Accepts the formats in the sheet:
     * "30th Jan 2026", "30th March 2026", "2026-12-09", "7/26/2026" (month first),
     * and "13/12/2026" (day first when the first number is above 12).
     */
    static LocalDate parseDate(String raw) {
        String s = raw.trim();
        if (s.isEmpty()) {
            throw new IllegalArgumentException("missing applied date");
        }
        if (s.matches("\\d{4}-\\d{1,2}-\\d{1,2}")) {
            return LocalDate.parse(s);
        }
        if (s.matches("\\d{1,2}/\\d{1,2}/\\d{4}")) {
            String[] p = s.split("/");
            int first = Integer.parseInt(p[0]);
            int second = Integer.parseInt(p[1]);
            int year = Integer.parseInt(p[2]);
            return first > 12
                    ? LocalDate.of(year, second, first)   // day/month/year
                    : LocalDate.of(year, first, second);  // month/day/year
        }
        String withoutOrdinal = s.replaceAll("(\\d+)(st|nd|rd|th)", "$1");
        for (String pattern : new String[]{"d MMM yyyy", "d MMMM yyyy"}) {
            try {
                return LocalDate.parse(withoutOrdinal, DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH));
            } catch (java.time.format.DateTimeParseException ignored) {
                // try the next pattern
            }
        }
        throw new IllegalArgumentException("unrecognized date: " + raw);
    }
}
