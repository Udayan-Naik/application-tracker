package com.udayan.job_tracker.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** One skill the profile may use. The tag is stored and sent to freehire; the label is shown in the UI. */
@Entity
@Table(name = "skill_catalog")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SkillCatalog {

    @Id
    @Column(length = 64)
    private String tag;

    @Column(nullable = false, length = 100)
    private String label;

    @Column(nullable = false, length = 32)
    private String category;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
