package com.human_resource.repository;

import com.human_resource.entity.Attendance;
import com.human_resource.entity.Employee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    // Find attendance of a specific employee on a specific date
    Optional<Attendance> findByEmployeeAndDate(Employee employee, LocalDate date);

    // Find all attendance records for a given date (for HR daily view)
    List<Attendance> findByDate(LocalDate date);

    // Find history of attendance for an individual employee
    List<Attendance> findByEmployeeOrderByDateDesc(Employee employee);
    
    List<Attendance> findByEmployeeAndDateBetweenOrderByDateAsc(
            Employee employee,
            LocalDate startDate,
            LocalDate endDate
    );

    // Keka metrics counters
    long countByDateAndStatus(LocalDate date, String status);

    long countByDateAndLateMarkTrue(LocalDate date);
}