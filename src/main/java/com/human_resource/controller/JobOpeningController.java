
package com.human_resource.controller;

import com.human_resource.entity.JobOpening;
import com.human_resource.repository.JobOpeningRepository;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
@RequestMapping("/job-openings")
public class JobOpeningController {

    private final JobOpeningRepository jobOpeningRepository;

    public JobOpeningController(
            JobOpeningRepository jobOpeningRepository) {
        this.jobOpeningRepository = jobOpeningRepository;
    }

    // Display all job openings
    @GetMapping
    public String viewJobs(Model model) {

        model.addAttribute(
                "jobOpenings",
                jobOpeningRepository.findAll()
        );

        return "job-openings";
    }

    // Display form to create a job
    @GetMapping("/new")
    public String showCreateForm(Model model) {

        model.addAttribute("jobOpening", new JobOpening());

        model.addAttribute("pageTitle", "Create Job Opening");

        return "job-opening-form";
    }

    // Save a new job or update an existing job
    @PostMapping("/save")
    public String saveJob(
            @ModelAttribute JobOpening jobOpening,
            RedirectAttributes redirectAttributes) {

        if (jobOpening.getOpeningsCount() == null
                || jobOpening.getOpeningsCount() < 1) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Number of openings must be at least 1."
            );

            return "redirect:/job-openings/new";
        }

        if (jobOpening.getId() == null) {
            jobOpening.setPostedDate(LocalDate.now());
            jobOpening.setJobStatus("OPEN");
        }

        jobOpeningRepository.save(jobOpening);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Job opening saved successfully!"
        );

        return "redirect:/job-openings";
    }

    // Display form to edit a job
    @GetMapping("/edit/{id}")
    public String editJob(
            @PathVariable Long id,
            Model model,
            RedirectAttributes redirectAttributes) {

        JobOpening jobOpening =
                jobOpeningRepository.findById(id).orElse(null);

        if (jobOpening == null) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Job opening not found."
            );

            return "redirect:/job-openings";
        }

        model.addAttribute("jobOpening", jobOpening);
        model.addAttribute("pageTitle", "Edit Job Opening");

        return "job-opening-form";
    }

    // Delete a job opening
    @PostMapping("/delete/{id}")
    public String deleteJob(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        if (!jobOpeningRepository.existsById(id)) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Job opening not found."
            );

            return "redirect:/job-openings";
        }

        jobOpeningRepository.deleteById(id);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Job opening deleted successfully!"
        );

        return "redirect:/job-openings";
    }

    // Change job status between OPEN and CLOSED
    @PostMapping("/toggle-status/{id}")
    public String toggleJobStatus(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        JobOpening jobOpening =
                jobOpeningRepository.findById(id).orElse(null);

        if (jobOpening == null) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Job opening not found."
            );

            return "redirect:/job-openings";
        }

        if ("OPEN".equalsIgnoreCase(jobOpening.getJobStatus())) {
            jobOpening.setJobStatus("CLOSED");
        } else {
            jobOpening.setJobStatus("OPEN");
        }

        jobOpeningRepository.save(jobOpening);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Job status updated successfully!"
        );

        return "redirect:/job-openings";
    }
}
