package com.udayan.job_tracker.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A deduplicated, scored job in the daily feed. Stays out of the tracker until the user applies. */
@Entity
@Table(name = "listings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Listing {

    @Id
    private UUID id = UUID.randomUUID();

    @Column(name = "dedup_key", nullable = false, unique = true, length = 64)
    private String dedupKey;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(nullable = false, length = 300)
    private String company;

    @Column(length = 300)
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(name = "work_mode", length = 20)
    private WorkMode workMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", length = 20)
    private EmploymentType jobType;

    @Column(name = "required_experience_min")
    private Integer requiredExperienceMin;

    @Column(name = "description_snippet")
    private String descriptionSnippet;

    /** Skill tags from the posting. Kept so a listing can be scored again if the profile changes. */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false)
    private String[] skills = new String[0];

    /** Deterministic score, recomputed on every refresh. */
    @Column(name = "rule_score", nullable = false)
    private int ruleScore;

    /** Model score, set once for listings on the AI shortlist. Null until the model has scored the listing. */
    @Column(name = "ai_score")
    private Integer aiScore;

    @Column(name = "ai_reason")
    private String aiReason;

    @Column(name = "ai_model")
    private String aiModel;

    @Column(nullable = false, length = 2000)
    private String url;

    @Column(name = "posted_at")
    private Instant postedAt;

    @Column(nullable = false)
    private int score = 0;

    /** Matched and missing skills, stored as JSON text so the UI can explain the score. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "score_details", columnDefinition = "jsonb")
    private String scoreDetails;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ListingStatus status = ListingStatus.NEW;

    @Column(name = "shown_on")
    private LocalDate shownOn;

    @Column(name = "first_seen_at", nullable = false)
    private Instant firstSeenAt;

    /** Set when the user applies from the Today view. Links the listing to its row in the tracker. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "applied_job_id")
    private Job appliedJob;

    @OneToMany(mappedBy = "listing", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ListingSource> sources = new ArrayList<>();

    public Listing(String dedupKey, String title, String company, String location, WorkMode workMode,
                   EmploymentType jobType, Integer requiredExperienceMin, String descriptionSnippet,
                   String url, Instant postedAt, Instant now) {
        this.dedupKey = dedupKey;
        this.title = title;
        this.company = company;
        this.location = location;
        this.workMode = workMode;
        this.jobType = jobType;
        this.requiredExperienceMin = requiredExperienceMin;
        this.descriptionSnippet = descriptionSnippet;
        this.url = url;
        this.postedAt = postedAt;
        this.firstSeenAt = now;
    }

    public void applyRuleScore(int ruleScore, String details) {
        this.ruleScore = ruleScore;
        this.scoreDetails = details;
        refreshFinalScore();
    }

    public void applyAiScore(int aiScore, String reason, String model) {
        this.aiScore = aiScore;
        this.aiReason = reason;
        this.aiModel = model;
        refreshFinalScore();
    }

    public void recordSkills(String[] skills) {
        this.skills = skills;
    }

    /** Final ranking value: 70% AI and 30% rule when the model has scored the listing, rule score otherwise. */
    private void refreshFinalScore() {
        this.score = aiScore == null ? ruleScore : Math.round(0.7f * aiScore + 0.3f * ruleScore);
    }

    /** True once the model has scored this listing. */
    public boolean hasAiScore() {
        return aiScore != null;
    }

    public void markShown(LocalDate day) {
        this.status = ListingStatus.SHOWN;
        this.shownOn = day;
    }

    public void dismiss() {
        this.status = ListingStatus.DISMISSED;
    }

    public void save() {
        this.status = ListingStatus.SAVED;
    }

    /** Called after the matching row is created in the tracker. */
    public void markApplied(Job job) {
        this.status = ListingStatus.APPLIED;
        this.appliedJob = job;
    }

    public void addSource(ListingSource source) {
        sources.add(source);
    }
}
