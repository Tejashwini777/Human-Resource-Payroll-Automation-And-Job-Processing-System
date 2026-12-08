
package com.human_resource.service;

import com.human_resource.entity.Candidate;
import com.human_resource.entity.JobApplication;
import com.human_resource.entity.JobOpening;

import com.human_resource.repository.CandidateRepository;
import com.human_resource.repository.JobApplicationRepository;
import com.human_resource.repository.JobOpeningRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@Service
public class JobApplicationService {

    private final JobApplicationRepository jobApplicationRepository;
    private final CandidateRepository candidateRepository;
    private final JobOpeningRepository jobOpeningRepository;

    // Constructor injection
    public JobApplicationService(
            JobApplicationRepository jobApplicationRepository,
            CandidateRepository candidateRepository,
            JobOpeningRepository jobOpeningRepository) {

        this.jobApplicationRepository = jobApplicationRepository;
        this.candidateRepository = candidateRepository;
        this.jobOpeningRepository = jobOpeningRepository;
    }

    // ==========================================
    // 1. SUBMIT JOB APPLICATION
    // ==========================================

    @Transactional
    public JobApplication submitApplication(
            String candidateEmail,
            Long jobId,
            JobApplication application,
            String resumePath) {

        if (candidateEmail == null || candidateEmail.isBlank()) {
            throw new IllegalArgumentException("Candidate email is required.");
        }

        if (jobId == null) {
            throw new IllegalArgumentException("Job ID is required.");
        }

        if (application == null) {
            throw new IllegalArgumentException("Application details are required.");
        }

        Candidate candidate = candidateRepository.findByEmail(
                candidateEmail.trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(() ->
                new IllegalArgumentException("Candidate profile not found.")
        );

        JobOpening job = jobOpeningRepository.findById(jobId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Job opening not found.")
                );

        if (!"OPEN".equalsIgnoreCase(job.getJobStatus())) {
            throw new IllegalArgumentException(
                    "This job is no longer accepting applications."
            );
        }

        boolean alreadyApplied =
                jobApplicationRepository.existsByCandidate_IdAndJobOpening_Id(
                        candidate.getId(),
                        job.getId()
                );

        if (alreadyApplied) {
            throw new IllegalArgumentException(
                    "You have already applied for this job."
            );
        }

        if (application.getMobileNo() == null
                || application.getMobileNo().isBlank()) {
            throw new IllegalArgumentException("Mobile number is required.");
        }

        if (application.getAddress() == null
                || application.getAddress().isBlank()) {
            throw new IllegalArgumentException("Address is required.");
        }

        if (application.getQualification() == null
                || application.getQualification().isBlank()) {
            throw new IllegalArgumentException("Qualification is required.");
        }

        if (application.getCollegeName() == null
                || application.getCollegeName().isBlank()) {
            throw new IllegalArgumentException("College name is required.");
        }

        if (application.getCgpa() == null
                || application.getCgpa().doubleValue() < 0
                || application.getCgpa().doubleValue() > 10) {
            throw new IllegalArgumentException(
                    "Please enter a valid CGPA between 0 and 10."
            );
        }

        if (resumePath == null || resumePath.isBlank()) {
            throw new IllegalArgumentException("Please upload your resume.");
        }

        // Set trusted candidate and job information
        application.setCandidate(candidate);
        application.setJobOpening(job);
        application.setApplicantName(candidate.getCandidateName());
        application.setEmail(candidate.getEmail());
        application.setResumePath(resumePath);

        // Set initial application status and date
        application.setStatus("APPLIED");
        application.setAppliedDate(LocalDate.now());

        return jobApplicationRepository.save(application);
    }

    // ==========================================
    // 2. GET CANDIDATE APPLICATIONS
    // ==========================================

    @Transactional(readOnly = true)
    public List<JobApplication> getMyApplications(String email) {

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Candidate email is required.");
        }

        return jobApplicationRepository
                .findByCandidate_EmailOrderByAppliedDateDesc(
                        email.trim().toLowerCase(Locale.ROOT)
                );
    }

    // ==========================================
    // 3. GET ALL APPLICATIONS FOR HR
    // ==========================================

    @Transactional(readOnly = true)
    public List<JobApplication> getAllApplications() {

        return jobApplicationRepository
                .findAllByOrderByAppliedDateDesc();
    }

    // ==========================================
    // 4. GET APPLICATION BY ID
    // ==========================================

    @Transactional(readOnly = true)
    public JobApplication getApplicationById(Long id) {

        if (id == null) {
            throw new IllegalArgumentException("Application ID is required.");
        }

        return jobApplicationRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Application not found.")
                );
    }

    // ==========================================
    // 5. UPDATE APPLICATION STATUS
    // ==========================================

    @Transactional
    public void updateApplicationStatus(
            Long applicationId,
            String status) {

        if (applicationId == null) {
            throw new IllegalArgumentException("Application ID is required.");
        }

        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException(
                    "Application status is required."
            );
        }

        String normalizedStatus =
                status.trim().toUpperCase(Locale.ROOT);

        List<String> allowedStatuses = List.of(
                "APPLIED",
                "SHORTLISTED",
                "INTERVIEW SCHEDULED",
                "SELECTED",
                "REJECTED"
        );

        if (!allowedStatuses.contains(normalizedStatus)) {
            throw new IllegalArgumentException("Invalid application status.");
        }

        JobApplication application =
                jobApplicationRepository.findById(applicationId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Application not found."
                                )
                        );

        application.setStatus(normalizedStatus);

        jobApplicationRepository.save(application);
    }
}
