
package com.human_resource.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "candidate")
public class Candidate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "candidate_name", nullable = false, length = 150)
    private String candidateName;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(name = "mobile_no", length = 15)
    private String mobileNo;

    @Column(length = 500)
    private String resume;

    // Profile registration status, not job application status
    @Column(length = 30)
    private String status = "REGISTERED";

    @Column(name = "registered_date", nullable = false)
    private LocalDate registeredDate = LocalDate.now();

    public Candidate() {
    }

    public Long getId() {
        return id;
    }

    public String getCandidateName() {
        return candidateName;
    }

    public void setCandidateName(String candidateName) {
        this.candidateName = candidateName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getMobileNo() {
        return mobileNo;
    }

    public void setMobileNo(String mobileNo) {
        this.mobileNo = mobileNo;
    }

    public String getResume() {
        return resume;
    }

    public void setResume(String resume) {
        this.resume = resume;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDate getRegisteredDate() {
        return registeredDate;
    }

    public void setRegisteredDate(LocalDate registeredDate) {
        this.registeredDate = registeredDate;
    }
}
