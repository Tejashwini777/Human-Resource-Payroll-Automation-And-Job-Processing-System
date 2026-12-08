
package com.human_resource.repository;

import com.human_resource.entity.ProjectTask;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProjectTaskRepository
        extends JpaRepository<ProjectTask, Long> {

    // Fetch assigned employee along with project tasks
    @EntityGraph(attributePaths = {"assignedTo"})
    List<ProjectTask> findByProjectId(Long projectId);

    // Fetch project and employee details for employee dashboard
    @EntityGraph(attributePaths = {"assignedTo", "project"})
    List<ProjectTask> findByAssignedToId(Long employeeId);

    // Find tasks by status
    List<ProjectTask> findByStatus(String status);
}
