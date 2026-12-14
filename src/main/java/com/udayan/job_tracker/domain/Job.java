package com.udayan.job_tracker.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(name = "jobs")
public class Job {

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

    @Column(name = "title_normalized", nullable = false, length = 500)
    private String titleNormalized;

    @Column(name = "company_normalized", nullable = false, length = 300)
    private String companyNormalized;

    @Column(name = "location_normalized", length = 300)
    private String locationNormalized;

    @Column(name = "first_seen_at", nullable = false)
    private Instant firstSeenAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    @Column(nullable = false, length = 20)
    private String lifecycle = "ACTIVE";

    @Enumerated(EnumType.STRING)
    @Column(name = "application_status", length = 20)
    private ApplicationStatus applicationStatus;

    @Column(length = 100)
    private String experience;

    @Column(name = "job_type", length = 20)
    private String jobType;

    @OneToMany(mappedBy = "job", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<JobSource> sources = new ArrayList<>();

    @OneToMany(mappedBy = "job", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("changedAt ASC")
    private List<StatusHistory> history = new ArrayList<>();

    protected Job() {
    }

    public Job(String title, String company, String location, String dedupKey,
               ApplicationStatus status, String experience, String jobType, Instant now) {
        this.title = title;
        this.company = company;
        this.location = location;
        this.dedupKey = dedupKey;
        this.titleNormalized = normalize(title);
        this.companyNormalized = normalize(company);
        this.locationNormalized = location == null ? null : normalize(location);
        this.firstSeenAt = now;
        this.lastSeenAt = now;
        this.applicationStatus = status;
        this.experience = experience;
        this.jobType = jobType;
        this.history.add(new StatusHistory(this, null, status, now));
    }

    /** Records a status change. Does nothing if the status is unchanged. */
    public void changeStatus(ApplicationStatus to, Instant at) {
        if (to == applicationStatus) {
            return;
        }
        history.add(new StatusHistory(this, applicationStatus, to, at));
        applicationStatus = to;
    }

    public void updateDetails(String title, String company, String location, String dedupKey,
                              String experience, String jobType) {
        this.title = title;
        this.titleNormalized = normalize(title);
        this.company = company;
        this.companyNormalized = normalize(company);
        this.location = location;
        this.locationNormalized = location == null ? null : normalize(location);
        this.dedupKey = dedupKey;
        this.experience = experience;
        this.jobType = jobType;
    }

    public void addSource(JobSource source) {
        sources.add(source);
    }

    /** Lowercase, trimmed, single spaces. Used for matching duplicates. */
    public static String normalize(String text) {
        return text.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public UUID getId() { return id; }
    public String getDedupKey() { return dedupKey; }
    public String getTitle() { return title; }
    public String getCompany() { return company; }
    public String getLocation() { return location; }
    public Instant getFirstSeenAt() { return firstSeenAt; }
    public ApplicationStatus getApplicationStatus() { return applicationStatus; }
    public String getExperience() { return experience; }
    public String getJobType() { return jobType; }
    public List<JobSource> getSources() { return sources; }
    public List<StatusHistory> getHistory() { return history; }
}
