
package com.human_resource.service;

import com.human_resource.entity.Attendance;
import com.human_resource.entity.Designation;
import com.human_resource.entity.Employee;
import com.human_resource.entity.LeaveRequest;
import com.human_resource.entity.Payroll;

import com.human_resource.repository.AttendanceRepository;
import com.human_resource.repository.EmployeeRepository;
import com.human_resource.repository.LeaveRequestRepository;
import com.human_resource.repository.PayrollRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class PayrollService {

    private final PayrollRepository payrollRepository;
    private final EmployeeRepository employeeRepository;
    private final AttendanceRepository attendanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;

    // PF is fixed at 12%, as agreed.
    private static final BigDecimal PF_RATE =
            new BigDecimal("12.0");

    // Tax percentage comes from application.properties.
    @Value("${payroll.tax-rate:0.0}")
    private BigDecimal taxRate;

    public PayrollService(
            PayrollRepository payrollRepository,
            EmployeeRepository employeeRepository,
            AttendanceRepository attendanceRepository,
            LeaveRequestRepository leaveRequestRepository) {

        this.payrollRepository = payrollRepository;
        this.employeeRepository = employeeRepository;
        this.attendanceRepository = attendanceRepository;
        this.leaveRequestRepository = leaveRequestRepository;
    }

    /*
     * Generate payroll for all eligible employees for one completed month.
     *
     * Eligible:
     * ACTIVE employees
     * HR, MANAGER and EMPLOYEE designations
     * Basic salary greater than zero
     *
     * Existing payroll records are skipped.
     */
    @Transactional
    public List<Payroll> generateMonthlyPayroll(String salaryMonth) {

        YearMonth month = validateSalaryMonth(salaryMonth);

        // Do not calculate payroll for the current or a future month.
        YearMonth currentMonth = YearMonth.now();

        if (!month.isBefore(currentMonth)) {
            throw new IllegalArgumentException(
                    "Payroll can only be generated for a completed month."
            );
        }

        if (taxRate == null || taxRate.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Payroll tax rate cannot be negative."
            );
        }

        List<Employee> employees = employeeRepository.findAll();

        List<Payroll> generatedPayrolls = new ArrayList<>();

        for (Employee employee : employees) {

            if (!isEligibleEmployee(employee)) {
                continue;
            }

            // Skip employees whose payroll already exists.
            if (payrollRepository.existsByEmployeeAndSalaryMonth(
                    employee, salaryMonth)) {
                continue;
            }
            
            if (employee.getDateOfJoining() != null
                    && employee.getDateOfJoining().isAfter(month.atEndOfMonth())) {
                continue;
            }
            

            Payroll payroll = calculateEmployeePayroll(employee, month);

            generatedPayrolls.add(payrollRepository.save(payroll));
        }

        return generatedPayrolls;
    }

    /*
     * Check whether an employee can receive payroll.
     */
    private boolean isEligibleEmployee(Employee employee) {

        if (!"ACTIVE".equalsIgnoreCase(employee.getStatus())) {
            return false;
        }

        if (employee.getDesignation() == null
                || employee.getDesignation() == Designation.CANDIDATE) {
            return false;
        }

        return employee.getBasicSalary() != null
                && employee.getBasicSalary().compareTo(BigDecimal.ZERO) > 0;
    }

    /*
     * Calculate payroll for one employee.
     */
    

   private Payroll calculateEmployeePayroll(
        Employee employee,
        YearMonth month) {

    LocalDate monthStart = month.atDay(1);
    LocalDate monthEnd = month.atEndOfMonth();

    // Start counting from the employee's joining date.
    LocalDate joiningDate = employee.getDateOfJoining();

    LocalDate effectiveStart = joiningDate != null
            && joiningDate.isAfter(monthStart)
            ? joiningDate
            : monthStart;

    if (effectiveStart.isAfter(monthEnd)) {
        throw new IllegalArgumentException(
                "Employee joined after the selected salary month."
        );
    }

    // Fetch attendance records for the selected month.
    List<Attendance> attendanceRecords =
            attendanceRepository.findByEmployeeAndDateBetweenOrderByDateAsc(
                    employee,
                    effectiveStart,
                    monthEnd
            );

    Set<LocalDate> presentDates = new HashSet<>();
    Set<LocalDate> halfDayDates = new HashSet<>();
    Set<LocalDate> absentDates = new HashSet<>();

    for (Attendance attendance : attendanceRecords) {

        String status = attendance.getStatus();

        if (status == null || attendance.getDate() == null) {
            continue;
        }

        status = status.trim().toUpperCase();

        if ("IN_PROGRESS".equals(status)) {
            throw new IllegalArgumentException(
                    "Complete IN_PROGRESS attendance for employee "
                            + employee.getEmpCode()
                            + " before generating payroll."
            );
        }

        switch (status) {
            case "PRESENT":
                presentDates.add(attendance.getDate());
                break;

            case "HALF_DAY":
                halfDayDates.add(attendance.getDate());
                break;

            case "ABSENT":
                absentDates.add(attendance.getDate());
                break;

            default:
                // Unknown attendance status is not automatically
                // treated as an unpaid absence.
                break;
        }
    }

    // Fetch approved leaves overlapping the selected month.
    List<LeaveRequest> approvedLeaves =
            leaveRequestRepository
                    .findByEmployeeAndStatusAndFromDateLessThanEqualAndToDateGreaterThanEqual(
                            employee,
                            "APPROVED",
                            monthEnd,
                            effectiveStart
                    );

    Set<LocalDate> approvedLeaveDates = new HashSet<>();

    for (LeaveRequest leave : approvedLeaves) {

        LocalDate leaveStart = leave.getFromDate().isAfter(effectiveStart)
                ? leave.getFromDate()
                : effectiveStart;

        LocalDate leaveEnd = leave.getToDate().isBefore(monthEnd)
                ? leave.getToDate()
                : monthEnd;

        for (LocalDate date = leaveStart;
                !date.isAfter(leaveEnd);
                date = date.plusDays(1)) {

            if (isWorkingDay(date)) {
                approvedLeaveDates.add(date);
            }
        }
    }

    int workingDays = 0;
    int presentDays = 0;
    int halfDays = 0;
    int absentDays = 0;
    int paidLeaveDays = 0;

    BigDecimal lopDays = BigDecimal.ZERO;

    /*
     * Payroll attendance rules:
     *
     * PRESENT       = 1 payable day
     * HALF_DAY      = 0.5 payable day; 0.5 LOP
     * APPROVED LEAVE = 1 payable day
     * ABSENT        = 0 payable days; 1 LOP
     * MISSING       = no automatic LOP
     *
     * Sunday is excluded.
     */

    for (LocalDate date = effectiveStart;
            !date.isAfter(monthEnd);
            date = date.plusDays(1)) {

        if (!isWorkingDay(date)) {
            continue;
        }

        workingDays++;

        // Approved leave takes priority over an absent record.
        if (approvedLeaveDates.contains(date)) {
            paidLeaveDays++;
        }
        else if (presentDates.contains(date)) {
            presentDays++;
        }
        else if (halfDayDates.contains(date)) {
            halfDays++;
            lopDays = lopDays.add(new BigDecimal("0.5"));
        }
        else if (absentDates.contains(date)) {
            absentDays++;
            lopDays = lopDays.add(BigDecimal.ONE);
        }

        // Missing attendance does not automatically create LOP.
    }

    BigDecimal monthlyBasic = employee.getBasicSalary()
            .setScale(2, RoundingMode.HALF_UP);

    BigDecimal totalWorkingDays = BigDecimal.valueOf(workingDays);

    // Calculate daily salary.
    BigDecimal dailySalary = workingDays == 0
            ? BigDecimal.ZERO
            : monthlyBasic.divide(
                    totalWorkingDays,
                    8,
                    RoundingMode.HALF_UP
            );

    // LOP amount for full and half-day absences.
    BigDecimal lopAmount = dailySalary
            .multiply(lopDays)
            .setScale(2, RoundingMode.HALF_UP);

    // Do not allow LOP to exceed monthly basic salary.
    if (lopAmount.compareTo(monthlyBasic) > 0) {
        lopAmount = monthlyBasic;
    }

    // Salary remaining after LOP.
    BigDecimal earnedBasic = monthlyBasic.subtract(lopAmount)
            .setScale(2, RoundingMode.HALF_UP);

    // PF = 12% of earned basic salary.
    BigDecimal pfAmount = earnedBasic
            .multiply(PF_RATE)
            .divide(
                    new BigDecimal("100"),
                    2,
                    RoundingMode.HALF_UP
            );

    // Tax = configured percentage of earned basic salary.
    BigDecimal taxAmount = earnedBasic
            .multiply(taxRate)
            .divide(
                    new BigDecimal("100"),
                    2,
                    RoundingMode.HALF_UP
            );

    BigDecimal totalDeductions = lopAmount
            .add(pfAmount)
            .add(taxAmount);

    BigDecimal netPay = monthlyBasic
            .subtract(totalDeductions)
            .setScale(2, RoundingMode.HALF_UP);

    if (netPay.compareTo(BigDecimal.ZERO) < 0) {
        throw new IllegalArgumentException(
                "Invalid payroll calculation for employee "
                        + employee.getEmpCode()
                        + ". Check PF and tax configuration."
        );
    }

    Payroll payroll = new Payroll();

    payroll.setEmployee(employee);
    payroll.setSalaryMonth(month.toString());
    payroll.setMonthlyBasic(monthlyBasic);
    payroll.setLopAmount(lopAmount);
    payroll.setPfAmount(pfAmount);
    payroll.setTaxAmount(taxAmount);
    payroll.setNetPay(netPay);
    payroll.setPaymentStatus("GENERATED");

    return payroll;
}

   
   @Transactional(readOnly = true)
   public Payroll getPayrollById(Long payrollId) {

       return payrollRepository.findById(payrollId)
               .orElseThrow(() ->
                       new IllegalArgumentException(
                               "Payroll record not found."
                       )
               );
   }
    
    
    /*
     * Monday to Saturday are working days.
     * Sunday is weekly off.
     */
    private boolean isWorkingDay(LocalDate date) {

        DayOfWeek day = date.getDayOfWeek();

        return day != DayOfWeek.SUNDAY;
    }

    /*
     * Validate YYYY-MM salary month.
     */
    private YearMonth validateSalaryMonth(String salaryMonth) {

        try {

            if (salaryMonth == null
                    || !salaryMonth.matches("\\d{4}-\\d{2}")) {
                throw new DateTimeParseException(
                        "Invalid format",
                        salaryMonth == null ? "" : salaryMonth,
                        0
                );
            }

            return YearMonth.parse(salaryMonth);

        } catch (DateTimeParseException e) {

            throw new IllegalArgumentException(
                    "Invalid salary month. Use YYYY-MM format."
            );
        }
    }

    // Get all payroll records.
    @Transactional(readOnly = true)
    public List<Payroll> getAllPayrolls() {

        return payrollRepository.findAllByOrderByGeneratedDateDesc();
    }

    // Get payroll records for one employee.
    @Transactional(readOnly = true)
    public List<Payroll> getEmployeePayroll(Long employeeId) {

        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Employee not found.")
                );

        return payrollRepository
                .findByEmployeeOrderByGeneratedDateDesc(employee);
    }

    // Get payroll records for a particular month.
    @Transactional(readOnly = true)
    public List<Payroll> getPayrollByMonth(String salaryMonth) {

        validateSalaryMonth(salaryMonth);

        return payrollRepository
                .findBySalaryMonthOrderByEmployee_FirstNameAsc(salaryMonth);
    }

    // Mark payroll as paid.
    @Transactional
    public Payroll markAsPaid(Long payrollId) {

        Payroll payroll = payrollRepository.findById(payrollId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Payroll record not found."
                        )
                );

        if ("PAID".equalsIgnoreCase(payroll.getPaymentStatus())) {
            throw new IllegalArgumentException(
                    "This payroll has already been marked as paid."
            );
        }

        payroll.setPaymentStatus("PAID");

        return payrollRepository.save(payroll);
    }
}
