
package com.human_resource.controller;

import com.human_resource.entity.Employee;
import com.human_resource.entity.Project;
import com.human_resource.entity.ProjectTask;

import com.human_resource.repository.EmployeeRepository;
import com.human_resource.service.ProjectService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/admin/projects")
public class ProjectController {

    private final ProjectService projectService;
    private final EmployeeRepository employeeRepository;

    // Constructor injection
    public ProjectController(
            ProjectService projectService,
            EmployeeRepository employeeRepository) {

        this.projectService = projectService;
        this.employeeRepository = employeeRepository;
    }

    // 1. Display all projects
    @GetMapping
    public String showProjects(Model model) {

        model.addAttribute("projects",
                projectService.getAllProjects());

        return "projects";
    }

    // 2. Display project creation form
    @GetMapping("/new")
    public String showCreateProjectForm(Model model) {

        model.addAttribute("project", new Project());

        return "project-form";
    }

    // 3. Create project
    @PostMapping("/create")
    public String createProject(
            @ModelAttribute("project") Project project,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        try {

            Employee loggedInEmployee =
                    employeeRepository.findByEmail(principal.getName())
                            .orElseThrow(() ->
                                    new IllegalArgumentException(
                                            "Logged-in employee not found"));

            projectService.createProject(
                    project, loggedInEmployee.getId());

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Project created successfully!");

            return "redirect:/admin/projects";

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage());

            return "redirect:/admin/projects/new";
        }
    }

    // 4. Display project details
    @GetMapping("/{projectId}")
    public String showProjectDetails(
            @PathVariable Long projectId,
            Model model) {

        model.addAttribute("project",
                projectService.getProjectById(projectId));

        model.addAttribute("projectEmployees",
                projectService.getProjectEmployees(projectId));

        model.addAttribute("tasks",
                projectService.getProjectTasks(projectId));

        model.addAttribute("employees",
                employeeRepository.findAll().stream()
                        .filter(e -> "ACTIVE".equalsIgnoreCase(e.getStatus()))
                        .filter(e -> e.getDesignation() != null
                                && (e.getDesignation().name().equals("EMPLOYEE")
                                || e.getDesignation().name().equals("MANAGER")))
                        .toList());

        model.addAttribute("task", new ProjectTask());

        return "project-details";
    }

    // 5. Update project
    @PostMapping("/update/{projectId}")
    public String updateProject(
            @PathVariable Long projectId,
            @ModelAttribute Project project,
            RedirectAttributes redirectAttributes) {

        try {

            projectService.updateProject(projectId, project);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Project updated successfully!");

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage());
        }

        return "redirect:/admin/projects/" + projectId;
    }

    // 6. Assign employee to project
    @PostMapping("/{projectId}/assign")
    public String assignEmployee(
            @PathVariable Long projectId,
            @RequestParam Long employeeId,
            RedirectAttributes redirectAttributes) {

        try {

            projectService.assignEmployee(projectId, employeeId);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Employee assigned successfully!");

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage());
        }

        return "redirect:/admin/projects/" + projectId;
    }

    // 7. Remove employee from project
    @PostMapping("/assignment/remove/{assignmentId}")
    public String removeEmployee(
            @PathVariable Long assignmentId,
            @RequestParam Long projectId,
            RedirectAttributes redirectAttributes) {

        try {

            projectService.removeEmployeeAssignment(assignmentId);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Employee removed from project!");

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage());
        }

        return "redirect:/admin/projects/" + projectId;
    }

    // 8. Create and assign project task
    @PostMapping("/{projectId}/tasks/create")
    public String createTask(
            @PathVariable Long projectId,
            @RequestParam(required = false) Long employeeId,
            @ModelAttribute("task") ProjectTask task,
            RedirectAttributes redirectAttributes) {

        try {

            projectService.createTask(
                    projectId, employeeId, task);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Task created successfully!");

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage());
        }

        return "redirect:/admin/projects/" + projectId;
    }

    // 9. Update task status
    @PostMapping("/tasks/update-status/{taskId}")
    public String updateTaskStatus(
            @PathVariable Long taskId,
            @RequestParam String status,
            @RequestParam Long projectId,
            RedirectAttributes redirectAttributes) {

        try {

            projectService.updateTaskStatus(taskId, status);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Task status updated successfully!");

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage());
        }

        return "redirect:/admin/projects/" + projectId;
    }
}
