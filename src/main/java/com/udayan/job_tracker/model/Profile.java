package com.udayan.job_tracker.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/** The candidate profile used for matching. Single row, id always 1. */
@Entity
@Table(name = "profile")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Profile {

    public static final int SINGLETON_ID = 1;

    @Id
    private Integer id = SINGLETON_ID;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false)
    private String[] skills = new String[0];

    @Column(name = "years_experience", nullable = false)
    private int yearsExperience;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "must_have_keywords", nullable = false)
    private String[] mustHaveKeywords = new String[0];

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "excluded_keywords", nullable = false)
    private String[] excludedKeywords = new String[0];

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "target_titles", nullable = false)
    private String[] targetTitles = new String[0];

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public void update(String[] skills, int yearsExperience, String[] mustHaveKeywords,
                       String[] excludedKeywords, String[] targetTitles, Instant now) {
        this.skills = skills;
        this.yearsExperience = yearsExperience;
        this.mustHaveKeywords = mustHaveKeywords;
        this.excludedKeywords = excludedKeywords;
        this.targetTitles = targetTitles;
        this.updatedAt = now;
    }
}
