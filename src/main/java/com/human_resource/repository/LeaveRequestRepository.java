
package com.human_resource.repository;

import com.human_resource.entity.Employee;
import com.human_resource.entity.LeaveRequest;
import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LeaveRequestRepository
        extends JpaRepository<LeaveRequest, Long> {

    // Get all pending leave requests
    List<LeaveRequest> findByStatusOrderByAppliedOnDesc(String status);

    // Get all leave requests
    List<LeaveRequest> findAllByOrderByAppliedOnDesc();

    // Get leave history of a particular employee
    List<LeaveRequest> findByEmployeeOrderByAppliedOnDesc(Employee employee);
    
    List<LeaveRequest> findByEmployeeAndStatusAndFromDateLessThanEqualAndToDateGreaterThanEqual(
            Employee employee,
            String status,
            LocalDate monthEnd,
            LocalDate monthStart
    );

    // Count leave requests by status
    long countByStatus(String status);
}
