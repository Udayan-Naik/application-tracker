package com.udayan.job_tracker.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/** Job search preferences, read at the start of each daily run. Single row, id always 1. */
@Entity
@Table(name = "search_preferences")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SearchPreferences {

    public static final int SINGLETON_ID = 1;

    @Id
    private Integer id = SINGLETON_ID;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "work_modes", nullable = false)
    private String[] workModes = new String[0];

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "job_types", nullable = false)
    private String[] jobTypes = new String[0];

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false)
    private String[] locations = new String[0];

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false)
    private String[] sources = new String[0];

    @Column(name = "daily_limit", nullable = false)
    private int dailyLimit = 10;

    @Column(name = "min_score", nullable = false)
    private int minScore = 0;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "run_times", nullable = false)
    private String[] runTimes = new String[] {"07:00"};

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public void update(String[] workModes, String[] jobTypes, String[] locations, String[] sources,
                       int dailyLimit, int minScore, String[] runTimes, Instant now) {
        this.workModes = workModes;
        this.jobTypes = jobTypes;
        this.locations = locations;
        this.sources = sources;
        this.dailyLimit = dailyLimit;
        this.minScore = minScore;
        this.runTimes = runTimes;
        this.updatedAt = now;
    }
}
