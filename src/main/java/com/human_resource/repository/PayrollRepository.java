
package com.human_resource.repository;

import com.human_resource.entity.Employee;
import com.human_resource.entity.Payroll;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PayrollRepository extends JpaRepository<Payroll, Long> {

    List<Payroll> findAllByOrderByGeneratedDateDesc();

    List<Payroll> findByEmployeeOrderByGeneratedDateDesc(Employee employee);

    List<Payroll> findBySalaryMonthOrderByEmployee_FirstNameAsc(
            String salaryMonth);

    Optional<Payroll> findByEmployeeAndSalaryMonth(
            Employee employee, String salaryMonth);

    boolean existsByEmployeeAndSalaryMonth(
            Employee employee, String salaryMonth);
}
