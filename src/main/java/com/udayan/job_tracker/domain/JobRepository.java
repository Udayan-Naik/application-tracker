package com.udayan.job_tracker.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface JobRepository extends JpaRepository<Job, UUID> {

    boolean existsByDedupKey(String dedupKey);

    @Query("select j from Job j join j.sources s where s.sourceUrl = :url")
    Optional<Job> findByUrl(@Param("url") String url);
}
