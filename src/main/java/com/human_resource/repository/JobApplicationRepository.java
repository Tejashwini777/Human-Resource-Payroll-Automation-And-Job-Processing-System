package com.human_resource.repository;

import com.human_resource.entity.JobApplication;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobApplicationRepository
        extends JpaRepository<JobApplication, Long> {

    @EntityGraph(attributePaths = {"jobOpening"})
    List<JobApplication> findAllByOrderByAppliedDateDesc();

    @EntityGraph(attributePaths = {"jobOpening"})
    List<JobApplication> findByCandidate_EmailOrderByAppliedDateDesc(
            String email
    );

    @EntityGraph(attributePaths = {"jobOpening"})
    List<JobApplication> findByJobOpening_IdOrderByAppliedDateDesc(
            Long jobId
    );

    List<JobApplication> findByStatusOrderByAppliedDateDesc(String status);

    boolean existsByCandidate_IdAndJobOpening_Id(
            Long candidateId,
            Long jobId
    );
}