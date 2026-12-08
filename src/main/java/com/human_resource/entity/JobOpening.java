package com.human_resource.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "job_opening")
public class JobOpening {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "job_id")
    private Long id;

    @Column(name = "job_title", nullable = false, length = 150)
    private String jobTitle;

    @Column(length = 150)
    private String qualification;

    @Column(name = "required_skills", length = 1000)
    private String requiredSkills;

    @Column(name = "experience_required", length = 100)
    private String experienceRequired;

    @Column(name = "openings_count", nullable = false)
    private Integer openingsCount;

    @Column(name = "job_description", length = 2000)
    private String jobDescription;

    @Column(name = "job_status", nullable = false, length = 20)
    private String jobStatus = "OPEN";

    @Column(name = "posted_date", nullable = false)
    private LocalDate postedDate = LocalDate.now();

    public JobOpening() {
    }

    public Long getId() {
        return id;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public void setJobTitle(String jobTitle) {
        this.jobTitle = jobTitle;
    }

    public String getQualification() {
        return qualification;
    }

    public void setQualification(String qualification) {
        this.qualification = qualification;
    }

    public String getRequiredSkills() {
        return requiredSkills;
    }

    public void setRequiredSkills(String requiredSkills) {
        this.requiredSkills = requiredSkills;
    }

    public String getExperienceRequired() {
        return experienceRequired;
    }

    public void setExperienceRequired(String experienceRequired) {
        this.experienceRequired = experienceRequired;
    }

    public Integer getOpeningsCount() {
        return openingsCount;
    }

    public void setOpeningsCount(Integer openingsCount) {
        this.openingsCount = openingsCount;
    }

    public String getJobDescription() {
        return jobDescription;
    }

    public void setJobDescription(String jobDescription) {
        this.jobDescription = jobDescription;
    }

    public String getJobStatus() {
        return jobStatus;
    }

    public void setJobStatus(String jobStatus) {
        this.jobStatus = jobStatus;
    }

    public LocalDate getPostedDate() {
        return postedDate;
    }

    public void setPostedDate(LocalDate postedDate) {
        this.postedDate = postedDate;
    }
}