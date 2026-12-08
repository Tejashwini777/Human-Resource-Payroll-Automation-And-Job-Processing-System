
package com.human_resource.controller;

import com.human_resource.entity.Designation;
import com.human_resource.entity.Employee;
import com.human_resource.entity.JobApplication;
import com.human_resource.entity.JobOpening;

import com.human_resource.repository.EmployeeRepository;
import com.human_resource.repository.JobOpeningRepository;

import com.human_resource.service.JobApplicationService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.io.FileNotFoundException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

@Controller
public class JobApplicationController {

    private final JobApplicationService jobApplicationService;
    private final JobOpeningRepository jobOpeningRepository;
    private final EmployeeRepository employeeRepository;

    public JobApplicationController(
            JobApplicationService jobApplicationService,
            JobOpeningRepository jobOpeningRepository,
            EmployeeRepository employeeRepository) {

        this.jobApplicationService = jobApplicationService;
        this.jobOpeningRepository = jobOpeningRepository;
        this.employeeRepository = employeeRepository;
    }

    // ==========================================
    // COMMON: GET LOGGED-IN EMPLOYEE
    // ==========================================

    private Employee getLoggedInUser(Principal principal) {

        if (principal == null) {
            throw new IllegalArgumentException("Please log in first.");
        }

        return employeeRepository.findByEmail(
                principal.getName().trim().toLowerCase()
        ).orElseThrow(() ->
                new IllegalArgumentException("Account not found.")
        );
    }

    // ==========================================
    // 1. OPEN JOB APPLICATION FORM
    // ==========================================

    @GetMapping("/candidate/apply/{jobId}")
    public String showApplicationForm(
            @PathVariable Long jobId,
            Principal principal,
            Model model,
            RedirectAttributes ra) {

        try {

            Employee employee = getLoggedInUser(principal);

            if (employee.getDesignation() != Designation.CANDIDATE) {
                throw new IllegalArgumentException(
                        "Only candidates can apply for jobs."
                );
            }

            JobOpening job = jobOpeningRepository.findById(jobId)
                    .orElseThrow(() ->
                            new IllegalArgumentException("Job not found.")
                    );

            if (!"OPEN".equalsIgnoreCase(job.getJobStatus())) {
                throw new IllegalArgumentException(
                        "This job is no longer accepting applications."
                );
            }

            model.addAttribute("job", job);
            model.addAttribute("employee", employee);
            model.addAttribute("application", new JobApplication());

            return "job-application-form";

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "errorMessage",
                    e.getMessage()
            );

            return "redirect:/dashboard#section-jobs";
        }
    }

    // ==========================================
    // 2. SUBMIT JOB APPLICATION WITH RESUME
    // ==========================================

    @PostMapping("/candidate/apply/{jobId}")
    public String submitApplication(
            @PathVariable Long jobId,
            @ModelAttribute("application") JobApplication application,
            @RequestParam("resume") MultipartFile resumeFile,
            Principal principal,
            RedirectAttributes ra) {

        String resumePath = null;

        try {

            Employee employee = getLoggedInUser(principal);

            if (employee.getDesignation() != Designation.CANDIDATE) {
                throw new IllegalArgumentException(
                        "Only candidates can submit job applications."
                );
            }

            // Save uploaded resume
            resumePath = storeResumeFile(resumeFile);

            // Submit application with saved resume path
            jobApplicationService.submitApplication(
                    employee.getEmail(),
                    jobId,
                    application,
                    resumePath
            );

            ra.addFlashAttribute(
                    "successMessage",
                    "Your job application was submitted successfully."
            );

            return "redirect:/dashboard#section-applications";

        } catch (Exception e) {

            // Delete uploaded file if application submission fails
            deleteResumeFile(resumePath);

            ra.addFlashAttribute(
                    "errorMessage",
                    "Application submission failed: " + e.getMessage()
            );

            return "redirect:/candidate/apply/" + jobId;
        }
    }

    // ==========================================
    // 3. SAVE RESUME FILE
    // ==========================================

    private String storeResumeFile(MultipartFile resumeFile) {

        if (resumeFile == null || resumeFile.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please upload your resume."
            );
        }

        // Maximum file size: 5 MB
        if (resumeFile.getSize() > 5 * 1024 * 1024) {
            throw new IllegalArgumentException(
                    "Resume size must not exceed 5 MB."
            );
        }

        String originalFilename = resumeFile.getOriginalFilename();

        if (originalFilename == null || !originalFilename.contains(".")) {
            throw new IllegalArgumentException(
                    "Invalid resume file."
            );
        }

        // Extract extension
        String extension = originalFilename.substring(
                originalFilename.lastIndexOf(".") + 1
        ).toLowerCase();

        // Allow only PDF, DOC and DOCX
        if (!extension.equals("pdf")
                && !extension.equals("doc")
                && !extension.equals("docx")) {

            throw new IllegalArgumentException(
                    "Only PDF, DOC and DOCX files are allowed."
            );
        }

        // Generate unique filename
        String storedFilename = UUID.randomUUID() + "." + extension;

        // Create upload directory
        Path uploadDirectory = Paths.get("uploads", "resumes")
                .toAbsolutePath()
                .normalize();

        try {

            Files.createDirectories(uploadDirectory);

            Path destination = uploadDirectory
                    .resolve(storedFilename)
                    .normalize();

            // Ensure destination remains inside upload directory
            if (!destination.startsWith(uploadDirectory)) {
                throw new IllegalArgumentException("Invalid file location.");
            }

            // Copy uploaded file
            Files.copy(
                    resumeFile.getInputStream(),
                    destination
            );

            return "uploads/resumes/" + storedFilename;

        } catch (IOException e) {

            throw new RuntimeException(
                    "Unable to save resume file.",
                    e
            );
        }
    }

    // ==========================================
    // 4. DELETE RESUME IF APPLICATION FAILS
    // ==========================================

    private void deleteResumeFile(String resumePath) {

        if (resumePath == null || resumePath.isBlank()) {
            return;
        }

        try {

            Path filePath = Paths.get(resumePath)
                    .toAbsolutePath()
                    .normalize();

            Path uploadDirectory = Paths.get("uploads", "resumes")
                    .toAbsolutePath()
                    .normalize();

            if (filePath.startsWith(uploadDirectory)) {
                Files.deleteIfExists(filePath);
            }

        } catch (IOException e) {

            System.err.println(
                    "Unable to delete unused resume: " + e.getMessage()
            );
        }
    }

    // ==========================================
    // 5. CANDIDATE: MY APPLICATIONS
    // ==========================================

    @GetMapping("/candidate/my-applications")
    public String myApplications(
            Principal principal,
            Model model) {

        Employee employee = getLoggedInUser(principal);

        if (employee.getDesignation() != Designation.CANDIDATE) {
            throw new IllegalArgumentException(
                    "Only candidates can access this page."
            );
        }

        List<JobApplication> applications =
                jobApplicationService.getMyApplications(
                        employee.getEmail()
                );

        model.addAttribute("applications", applications);

        return "candidate-applications";
    }

    // ==========================================
    // 6. HR: JOB APPLICANTS LIST
    // ==========================================

    @GetMapping("/admin/job-applicants")
    public String jobApplicants(
            Principal principal,
            Model model) {

        Employee employee = getLoggedInUser(principal);

        if (employee.getDesignation() != Designation.HR) {
            throw new IllegalArgumentException(
                    "Only HR can access the applicants list."
            );
        }

        model.addAttribute(
                "applications",
                jobApplicationService.getAllApplications()
        );

        model.addAttribute(
                "jobOpenings",
                jobOpeningRepository.findAll()
        );

        return "job-applicants";
    }

    // ==========================================
    // 7. HR: UPDATE APPLICATION STATUS
    // ==========================================

    @PostMapping("/admin/job-applicants/{id}/status")
    public String updateApplicationStatus(
            @PathVariable Long id,
            @RequestParam("status") String status,
            Principal principal,
            RedirectAttributes ra) {

        try {

            Employee employee = getLoggedInUser(principal);

            if (employee.getDesignation() != Designation.HR) {
                throw new IllegalArgumentException(
                        "Only HR can update application status."
                );
            }

            jobApplicationService.updateApplicationStatus(id, status);

            ra.addFlashAttribute(
                    "successMessage",
                    "Application status updated successfully."
            );

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "errorMessage",
                    "Could not update status: " + e.getMessage()
            );
        }

        return "redirect:/admin/job-applicants";
    }

    // ==========================================
    // 8. HR: VIEW / DOWNLOAD CANDIDATE RESUME
    // ==========================================

    @GetMapping("/admin/job-applicants/{id}/resume")
    public ResponseEntity<Resource> viewResume(
            @PathVariable Long id,
            Principal principal) {

        try {
            // Verify logged-in user
            Employee employee = getLoggedInUser(principal);

            // Only HR can view candidate resumes
            if (employee.getDesignation() != Designation.HR) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Only HR can view candidate resumes."
                );
            }

            // Find application
            JobApplication application =
                    jobApplicationService.getApplicationById(id);

            String resumePath = application.getResumePath();

            if (resumePath == null || resumePath.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Resume has not been uploaded."
                );
            }

            // Resolve the saved resume path safely
            Path uploadDirectory = Paths.get(
                    "uploads", "resumes"
            ).toAbsolutePath().normalize();

            Path filePath = Paths.get(resumePath)
                    .toAbsolutePath()
                    .normalize();

            // Prevent access outside the resume directory
            if (!filePath.startsWith(uploadDirectory)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid resume file path."
                );
            }

            // Check whether file exists
            if (!Files.exists(filePath)
                    || !Files.isRegularFile(filePath)
                    || !Files.isReadable(filePath)) {

                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Resume file not found on the server."
                );
            }

            Resource resource = new UrlResource(filePath.toUri());

            if (!resource.exists() || !resource.isReadable()) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Unable to read resume file."
                );
            }

            String fileName = filePath.getFileName().toString();
            String extension = fileName.substring(
                    fileName.lastIndexOf(".") + 1
            ).toLowerCase();

            MediaType mediaType;
            boolean openInline;

            switch (extension) {
                case "pdf":
                    mediaType = MediaType.APPLICATION_PDF;
                    openInline = true;
                    break;

                case "doc":
                    mediaType = MediaType.parseMediaType(
                            "application/msword"
                    );
                    openInline = false;
                    break;

                case "docx":
                    mediaType = MediaType.parseMediaType(
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    );
                    openInline = false;
                    break;

                default:
                    throw new ResponseStatusException(
                            HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                            "Unsupported resume format."
                    );
            }

            HttpHeaders headers = new HttpHeaders();

            headers.setContentType(mediaType);

            headers.setContentDisposition(
                    (openInline
                            ? org.springframework.http.ContentDisposition.inline()
                            : org.springframework.http.ContentDisposition.attachment())
                            .filename(fileName)
                            .build()
            );

            headers.setContentLength(Files.size(filePath));

            return new ResponseEntity<>(
                    resource,
                    headers,
                    HttpStatus.OK
            );

        } catch (ResponseStatusException e) {
            throw e;

        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to open candidate resume.",
                    e
            );
        }
    }


}
