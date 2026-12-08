
package com.human_resource.repository;

import com.human_resource.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    // Projects managed by a particular manager
    List<Project> findByManagerId(Long managerId);

    // Projects created by a particular employee
    List<Project> findByCreatedById(Long employeeId);
}
