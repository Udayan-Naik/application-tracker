package com.udayan.job_tracker.repository;

import com.udayan.job_tracker.model.SkillCatalog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SkillCatalogRepository extends JpaRepository<SkillCatalog, String> {

    List<SkillCatalog> findAllByOrderBySortOrderAsc();
}
