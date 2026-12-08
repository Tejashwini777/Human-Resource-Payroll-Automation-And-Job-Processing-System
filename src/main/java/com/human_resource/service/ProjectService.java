
package com.human_resource.service;

import com.human_resource.entity.Designation;
import com.human_resource.entity.Employee;
import com.human_resource.entity.Project;
import com.human_resource.entity.ProjectEmployee;
import com.human_resource.entity.ProjectTask;

import com.human_resource.repository.EmployeeRepository;
import com.human_resource.repository.ProjectEmployeeRepository;
import com.human_resource.repository.ProjectRepository;
import com.human_resource.repository.ProjectTaskRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectEmployeeRepository projectEmployeeRepository;
    private final ProjectTaskRepository projectTaskRepository;
    private final EmployeeRepository employeeRepository;

    public ProjectService(
            ProjectRepository projectRepository,
            ProjectEmployeeRepository projectEmployeeRepository,
            ProjectTaskRepository projectTaskRepository,
            EmployeeRepository employeeRepository) {

        this.projectRepository = projectRepository;
        this.projectEmployeeRepository = projectEmployeeRepository;
        this.projectTaskRepository = projectTaskRepository;
        this.employeeRepository = employeeRepository;
    }

    // 1. Get all projects (HR)
    @Transactional(readOnly = true)
    public List<Project> getAllProjects() {
        return projectRepository.findAll();
    }

    // 2. Get project by ID
    @Transactional(readOnly = true)
    public Project getProjectById(Long projectId) {

        return projectRepository.findById(projectId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Project not found with ID: " + projectId));
    }

    // 3. Create project - backward-compatible method
    public Project createProject(Project project, Long createdById) {
        return createProject(project, createdById, null);
    }

    // 4. Create project with manager assignment
    public Project createProject(
            Project project,
            Long createdById,
            Long managerId) {

        validateProjectDates(project);

        Employee creator = employeeRepository.findById(createdById)
                .orElseThrow(() ->
                        new IllegalArgumentException("Creator employee not found"));

        project.setCreatedBy(creator);

        if (managerId != null) {
            Employee manager = getActiveManager(managerId);
            project.setManager(manager);
        } else {
            project.setManager(null);
        }

        if (project.getStatus() == null || project.getStatus().isBlank()) {
            project.setStatus("PLANNED");
        }

        return projectRepository.save(project);
    }

    // 5. Change project manager
    public Project assignManager(Long projectId, Long managerId) {

        Project project = getProjectById(projectId);

        Employee manager = getActiveManager(managerId);

        project.setManager(manager);

        return projectRepository.save(project);
    }

    // 6. Get projects managed by a manager
    @Transactional(readOnly = true)
    public List<Project> getManagerProjects(Long managerId) {
        return projectRepository.findByManagerId(managerId);
    }

    // 7. Get projects created by an employee
    @Transactional(readOnly = true)
    public List<Project> getCreatedProjects(Long employeeId) {
        return projectRepository.findByCreatedById(employeeId);
    }

    // 8. Update project
    public Project updateProject(Long projectId, Project updatedProject) {

        Project existingProject = getProjectById(projectId);

        validateProjectDates(updatedProject);

        existingProject.setProjectName(updatedProject.getProjectName());
        existingProject.setDescription(updatedProject.getDescription());
        existingProject.setStartDate(updatedProject.getStartDate());
        existingProject.setEndDate(updatedProject.getEndDate());

        if (updatedProject.getStatus() != null
                && !updatedProject.getStatus().isBlank()) {
            existingProject.setStatus(updatedProject.getStatus());
        }

        return projectRepository.save(existingProject);
    }

    // 9. Assign employee to project
    public ProjectEmployee assignEmployee(Long projectId, Long employeeId) {

        Project project = getProjectById(projectId);

        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Employee not found"));

        if (!"ACTIVE".equalsIgnoreCase(employee.getStatus())) {
            throw new IllegalArgumentException(
                    "Only active employees can be assigned to projects");
        }

        if (employee.getDesignation() == Designation.CANDIDATE) {
            throw new IllegalArgumentException(
                    "Candidates cannot be assigned to projects");
        }

        boolean alreadyAssigned =
                projectEmployeeRepository.existsByProjectIdAndEmployeeId(
                        projectId, employeeId);

        if (alreadyAssigned) {
            throw new IllegalArgumentException(
                    "Employee is already assigned to this project");
        }

        ProjectEmployee assignment = new ProjectEmployee();

        assignment.setProject(project);
        assignment.setEmployee(employee);
        assignment.setAssignedDate(LocalDate.now());

        return projectEmployeeRepository.save(assignment);
    }

    // 10. Get employees assigned to a project
    // FIX: Fetch employee details along with assignment
    @Transactional(readOnly = true)
    public List<ProjectEmployee> getProjectEmployees(Long projectId) {

        return projectEmployeeRepository
                .findByProjectIdWithEmployee(projectId);
    }

    // 11. Get projects assigned to an employee
    @Transactional(readOnly = true)
    public List<ProjectEmployee> getEmployeeProjects(Long employeeId) {

        return projectEmployeeRepository.findByEmployeeId(employeeId);
    }

    // 12. Remove employee assignment
    public void removeEmployeeAssignment(Long assignmentId) {

        ProjectEmployee assignment =
                projectEmployeeRepository.findById(assignmentId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Project employee assignment not found"));

        projectEmployeeRepository.delete(assignment);
    }

    // 13. Create project task
    public ProjectTask createTask(
            Long projectId,
            Long employeeId,
            ProjectTask task) {

        Project project = getProjectById(projectId);

        validateTaskDates(task);

        task.setProject(project);

        if (employeeId != null) {

            Employee employee = employeeRepository.findById(employeeId)
                    .orElseThrow(() ->
                            new IllegalArgumentException("Employee not found"));

            boolean assignedToProject =
                    projectEmployeeRepository.existsByProjectIdAndEmployeeId(
                            projectId, employeeId);

            if (!assignedToProject) {
                throw new IllegalArgumentException(
                        "Assign this employee to the project before assigning a task");
            }

            task.setAssignedTo(employee);

        } else {
            task.setAssignedTo(null);
        }

        if (task.getStatus() == null || task.getStatus().isBlank()) {
            task.setStatus("TODO");
        }

        if (task.getPriority() == null || task.getPriority().isBlank()) {
            task.setPriority("MEDIUM");
        }

        return projectTaskRepository.save(task);
    }

    // 14. Get all tasks of a project
    @Transactional(readOnly = true)
    public List<ProjectTask> getProjectTasks(Long projectId) {
        return projectTaskRepository.findByProjectId(projectId);
    }

    // 15. Get tasks assigned to an employee
    @Transactional(readOnly = true)
    public List<ProjectTask> getEmployeeTasks(Long employeeId) {
        return projectTaskRepository.findByAssignedToId(employeeId);
    }

    // 16. Get all tasks from projects managed by a manager
    @Transactional(readOnly = true)
    public List<ProjectTask> getManagerTasks(Long managerId) {

        List<Project> projects = getManagerProjects(managerId);

        List<ProjectTask> managerTasks = new ArrayList<>();

        for (Project project : projects) {
            managerTasks.addAll(
                    projectTaskRepository.findByProjectId(project.getId()));
        }

        return managerTasks;
    }

    // 17. Get tasks by status
    @Transactional(readOnly = true)
    public List<ProjectTask> getTasksByStatus(String status) {
        return projectTaskRepository.findByStatus(status);
    }

    // 18. Update task status
    public ProjectTask updateTaskStatus(Long taskId, String status) {

        ProjectTask task = projectTaskRepository.findById(taskId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Task not found"));

        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("Task status is required");
        }

        String normalizedStatus = status.trim().toUpperCase();

        if (!List.of("TODO", "IN_PROGRESS", "COMPLETED", "ON_HOLD")
                .contains(normalizedStatus)) {
            throw new IllegalArgumentException("Invalid task status");
        }

        task.setStatus(normalizedStatus);

        return projectTaskRepository.save(task);
    }

    // 19. Validate active manager
    private Employee getActiveManager(Long managerId) {

        Employee manager = employeeRepository.findById(managerId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Manager not found"));

        if (!"ACTIVE".equalsIgnoreCase(manager.getStatus())) {
            throw new IllegalArgumentException(
                    "Only active employees can be project managers");
        }

        if (manager.getDesignation() != Designation.MANAGER) {
            throw new IllegalArgumentException(
                    "Selected employee does not have MANAGER designation");
        }

        return manager;
    }

    // 20. Project date validation
    private void validateProjectDates(Project project) {

        if (project.getProjectName() == null
                || project.getProjectName().isBlank()) {
            throw new IllegalArgumentException("Project name is required");
        }

        if (project.getStartDate() == null) {
            throw new IllegalArgumentException("Project start date is required");
        }

        if (project.getEndDate() != null
                && project.getEndDate().isBefore(project.getStartDate())) {
            throw new IllegalArgumentException(
                    "Project end date cannot be before start date");
        }
    }

    // 21. Task date validation
    private void validateTaskDates(ProjectTask task) {

        if (task.getTaskName() == null || task.getTaskName().isBlank()) {
            throw new IllegalArgumentException("Task name is required");
        }

        if (task.getStartDate() != null
                && task.getDueDate() != null
                && task.getDueDate().isBefore(task.getStartDate())) {
            throw new IllegalArgumentException(
                    "Task due date cannot be before start date");
        }
    }
}
