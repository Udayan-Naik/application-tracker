package com.udayan.job_tracker.repository;

import com.udayan.job_tracker.model.SearchPreferences;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SearchPreferencesRepository extends JpaRepository<SearchPreferences, Integer> {
}
