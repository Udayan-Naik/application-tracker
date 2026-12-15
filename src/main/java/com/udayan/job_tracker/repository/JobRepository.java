package com.udayan.job_tracker.repository;

import com.udayan.job_tracker.model.Job;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface JobRepository extends JpaRepository<Job, UUID> {

    boolean existsByDedupKey(String dedupKey);

    boolean existsByDedupKeyAndIdNot(String dedupKey, UUID id);

    @Query("select count(j) from Job j join j.sources s where s.sourceJobId = :sourceJobId and j.id <> :id")
    long countOtherJobsWithSource(@Param("sourceJobId") String sourceJobId, @Param("id") UUID id);

    @Query("select j from Job j join j.sources s where s.sourceUrl = :url")
    Optional<Job> findByUrl(@Param("url") String url);
}
