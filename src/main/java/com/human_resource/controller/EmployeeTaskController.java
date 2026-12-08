
package com.human_resource.controller;

import com.human_resource.entity.Employee;
import com.human_resource.entity.ProjectTask;
import com.human_resource.repository.EmployeeRepository;
import com.human_resource.service.ProjectService;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/employee/tasks")
public class EmployeeTaskController {

    private final ProjectService projectService;
    private final EmployeeRepository employeeRepository;

    public EmployeeTaskController(
            ProjectService projectService,
            EmployeeRepository employeeRepository) {

        this.projectService = projectService;
        this.employeeRepository = employeeRepository;
    }

    // Employee updates the status of their own assigned task
    @PostMapping("/update-status/{taskId}")
    public String updateTaskStatus(
            @PathVariable Long taskId,
            @RequestParam String status,
            Principal principal,
            RedirectAttributes redirectAttributes) {

        try {
            Employee employee = employeeRepository
                    .findByEmail(principal.getName())
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "Employee not found"));

            // Allow only valid task statuses
            if (!status.equals("TODO")
                    && !status.equals("IN_PROGRESS")
                    && !status.equals("COMPLETED")) {

                throw new IllegalArgumentException(
                        "Invalid task status");
            }

            // Verify that this task belongs to the logged-in employee
            boolean isAssignedToEmployee =
                    projectService.getEmployeeTasks(employee.getId())
                            .stream()
                            .anyMatch(task ->
                                    task.getId().equals(taskId));

            if (!isAssignedToEmployee) {
                throw new IllegalArgumentException(
                        "You are not authorized to update this task");
            }

            projectService.updateTaskStatus(taskId, status);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Task status updated successfully!");

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage());
        }

        return "redirect:/dashboard#section-projects";
    }
}
