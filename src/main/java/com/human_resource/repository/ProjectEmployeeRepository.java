
package com.human_resource.repository;

import com.human_resource.entity.ProjectEmployee;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProjectEmployeeRepository
        extends JpaRepository<ProjectEmployee, Long> {

    // Fetch project assignments together with employee details
    @Query("""
        SELECT pe FROM ProjectEmployee pe
        JOIN FETCH pe.employee
        WHERE pe.project.id = :projectId
    """)
    List<ProjectEmployee> findByProjectIdWithEmployee(
            @Param("projectId") Long projectId);

    // Get projects assigned to an employee, including project details
    @EntityGraph(attributePaths = {"project"})
    List<ProjectEmployee> findByEmployeeId(Long employeeId);

    // Check whether employee is already assigned
    boolean existsByProjectIdAndEmployeeId(
            Long projectId, Long employeeId);
}
