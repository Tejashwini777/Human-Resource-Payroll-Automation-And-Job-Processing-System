package com.human_resource.repository;

import com.human_resource.entity.JobOpening;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobOpeningRepository
        extends JpaRepository<JobOpening, Long> {

    List<JobOpening> findByJobStatus(String jobStatus);
}