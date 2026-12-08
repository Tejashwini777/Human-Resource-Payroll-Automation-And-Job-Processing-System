package com.human_resource.controller;

import com.human_resource.entity.Attendance;
import com.human_resource.entity.Designation;
import com.human_resource.entity.Employee;
import com.human_resource.entity.LeaveRequest;
import com.human_resource.entity.Payroll;
import com.human_resource.entity.Project;
import com.human_resource.entity.JobOpening;
import com.human_resource.entity.JobApplication;

import com.human_resource.repository.EmployeeRepository;
import com.human_resource.repository.CandidateRepository;
import com.human_resource.repository.JobOpeningRepository;

import com.human_resource.service.AttendanceService;
import com.human_resource.service.LeaveService;
import com.human_resource.service.PayrollService;
import com.human_resource.service.ProjectService;
import com.human_resource.service.JobApplicationService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Controller
public class DashboardController {

    private final EmployeeRepository employeeRepository;
    private final AttendanceService attendanceService;
    private final PasswordEncoder passwordEncoder;
    private final LeaveService leaveService;
    private final PayrollService payrollService;
    private final ProjectService projectService;
    private final JobOpeningRepository jobOpeningRepository;
    private final CandidateRepository candidateRepository;
    private final JobApplicationService jobApplicationService;

    public DashboardController(
            EmployeeRepository employeeRepository,
            AttendanceService attendanceService,
            PasswordEncoder passwordEncoder,
            LeaveService leaveService,
            PayrollService payrollService, 
            ProjectService projectService,  
            JobOpeningRepository jobOpeningRepository,
            CandidateRepository candidateRepository,
            JobApplicationService jobApplicationService) {

        this.employeeRepository = employeeRepository;
        this.attendanceService = attendanceService;
        this.passwordEncoder = passwordEncoder;
        this.leaveService = leaveService;
        this.payrollService = payrollService;
        this.projectService = projectService;
        this.jobOpeningRepository = jobOpeningRepository;
        this.candidateRepository = candidateRepository;
        this.jobApplicationService = jobApplicationService;
    }

    // =====================================================
    // COMMON HELPERS
    // =====================================================

    private Employee getLoggedInEmployee(Principal principal) {

        if (principal == null) {
            throw new IllegalArgumentException("Please log in first.");
        }

        String email = principal.getName().trim().toLowerCase();

        return employeeRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException("Employee not found."));
    }

    private Employee requireHR(Principal principal) {

        Employee user = getLoggedInEmployee(principal);

        if (user.getDesignation() != Designation.HR) {
            throw new IllegalArgumentException(
                    "Only HR can perform this operation.");
        }

        return user;
    }

    private Employee requireHROrManager(Principal principal) {

        Employee user = getLoggedInEmployee(principal);

        if (user.getDesignation() != Designation.HR
                && user.getDesignation() != Designation.MANAGER) {

            throw new IllegalArgumentException(
                    "You are not authorized to perform this operation.");
        }

        return user;
    }

    // =====================================================
    // DASHBOARD
    // =====================================================

    @GetMapping("/dashboard")
    public String dashboard(Model model, Principal principal) {

        if (principal == null) {
            return "redirect:/login";
        }

        Employee employee;

        try {
            employee = getLoggedInEmployee(principal);
        } catch (Exception e) {
            return "redirect:/login?error";
        }

        Designation designation = employee.getDesignation();

        String role = designation != null
                ? designation.name()
                : "EMPLOYEE";

        model.addAttribute("employee", employee);
        model.addAttribute("role", role);
        model.addAttribute("todayDate", LocalDate.now());

        // Employee initials
        String initial = "";

        if (employee.getFirstName() != null
                && !employee.getFirstName().isBlank()) {

            initial += employee.getFirstName()
                    .substring(0, 1).toUpperCase();
        }

        if (employee.getLastName() != null
                && !employee.getLastName().isBlank()) {

            initial += employee.getLastName()
                    .substring(0, 1).toUpperCase();
        }

        model.addAttribute(
                "userInitial",
                initial.isEmpty() ? "U" : initial);
     // ==========================================
     // CANDIDATE DASHBOARD
     // ==========================================

     if (designation == Designation.CANDIDATE) {

         List<JobOpening> openJobs =
                 jobOpeningRepository.findByJobStatus("OPEN");

         model.addAttribute("jobOpenings", openJobs);

         model.addAttribute("totalAvailableJobs", openJobs.size());
         
         model.addAttribute(
                 "myApplications",
                 jobApplicationService.getMyApplications(employee.getEmail())
         );


         return "candidate-dashboard";
     }

        // Today's attendance
        try {

            model.addAttribute(
                    "todayAttendance",
                    attendanceService.getTodayAttendance(employee)
                            .orElse(null));

        } catch (Exception e) {

            model.addAttribute("todayAttendance", null);
            model.addAttribute(
                    "attendanceError",
                    "Could not load today's attendance.");
        }

        // Employee attendance history
        try {

            List<Attendance> myAttendance =
                    attendanceService.getEmployeeHistory(employee);

            model.addAttribute("myAttendance", myAttendance);

        } catch (Exception e) {

            e.printStackTrace();

            model.addAttribute(
                    "myAttendance",
                    new ArrayList<Attendance>());

            model.addAttribute(
                    "attendanceError",
                    "Could not load your attendance history.");
        }

        // Employee leave history
        try {

            model.addAttribute(
                    "myLeaveRequests",
                    leaveService.getMyLeaves(employee));

        } catch (Exception e) {

            e.printStackTrace();

            model.addAttribute(
                    "myLeaveRequests",
                    new ArrayList<LeaveRequest>());
        }

        model.addAttribute(
                "leaveBalance",
                employee.getLeaveBalance() != null
                        ? employee.getLeaveBalance()
                        : 0);

        // User roles
        boolean isAdmin = designation == Designation.HR
                || designation == Designation.MANAGER;

        boolean isHR = designation == Designation.HR;

        model.addAttribute("isAdmin", isAdmin);
        model.addAttribute("isHR", isHR);

        if (isHR) {
            loadAdminDashboardData(model);
            loadRecruitmentData(model);

        } else if (designation == Designation.MANAGER) {

            loadAdminDashboardData(model);

            // Replace all projects with only this manager's projects
            model.addAttribute(
                    "projects",
                    projectService.getManagerProjects(employee.getId())
            );

            model.addAttribute(
                    "managerTasks",
                    projectService.getManagerTasks(employee.getId())
            );

        } else if (designation == Designation.EMPLOYEE) {

            loadDefaultDashboardData(model);

            model.addAttribute(
                    "myProjectAssignments",
                    projectService.getEmployeeProjects(employee.getId())
            );

            model.addAttribute(
                    "myProjectTasks",
                    projectService.getEmployeeTasks(employee.getId())
            );

        } else {

            loadDefaultDashboardData(model);
        }

        // Payroll by role
        if (isHR) {

            loadPayrollDashboardData(model);

        } else if (designation == Designation.MANAGER
                || designation == Designation.EMPLOYEE) {

            try {

                List<Payroll> myPayrolls =
                        payrollService.getEmployeePayroll(employee.getId());

                model.addAttribute("myPayrolls", myPayrolls);

            } catch (Exception e) {

                e.printStackTrace();

                model.addAttribute(
                        "myPayrolls",
                        new ArrayList<Payroll>());
            }
        }

        return "dashboard";
    }
    
    
    

    // =====================================================
    // HR / MANAGER DASHBOARD DATA
    // =====================================================

    private void loadAdminDashboardData(Model model) {
    	
    	long jobOpeningCount =
    	        jobOpeningRepository.findByJobStatus("OPEN").size();

    	model.addAttribute("jobOpeningCount", jobOpeningCount);
    	
    	long registeredCandidateCount = candidateRepository.count();

    	model.addAttribute(
    	        "registeredCandidateCount",
    	        registeredCandidateCount
    	);
    	// Registered candidate profiles
    	try {
    	    model.addAttribute(
    	            "candidates",
    	            candidateRepository.findAllByOrderByRegisteredDateDesc());

    	} catch (Exception e) {
    	    e.printStackTrace();
    	    model.addAttribute("candidates", new ArrayList<>());
    	}
    	// Load projects from database
    	try {
    	    model.addAttribute("projects", projectService.getAllProjects());
    	} catch (Exception e) {
    	    e.printStackTrace();
    	    model.addAttribute("projects", new ArrayList<>());
    	}


List<Employee> allEmployees = employeeRepository.findAll();

// Pending employee requests (exclude candidates)
List<Employee> pendingEmployees = allEmployees.stream()
        .filter(e -> "PENDING".equalsIgnoreCase(e.getStatus()))
        .filter(e -> e.getDesignation() != null
                && e.getDesignation() != Designation.CANDIDATE)
        .toList();

// Active staff (exclude candidates)
List<Employee> activeEmployees = allEmployees.stream()
        .filter(e -> "ACTIVE".equalsIgnoreCase(e.getStatus()))
        .filter(e -> e.getDesignation() != null
                && e.getDesignation() != Designation.CANDIDATE)
        .toList();

// Employee directory (exclude candidates)
List<Employee> employeeDirectory = allEmployees.stream()
        .filter(e -> e.getDesignation() != Designation.CANDIDATE)
        .toList();

// Pass data to dashboard
model.addAttribute("pendingRequests", pendingEmployees);
model.addAttribute("activeEmployees", activeEmployees);
model.addAttribute("employeeDirectory", employeeDirectory);
model.addAttribute("activeEmployeeCount", activeEmployees.size());

// Registered candidate count
model.addAttribute(
        "registeredCandidateCount",
        candidateRepository.count()
);



        // Leave requests
        try {

            model.addAttribute(
                    "pendingLeaves",
                    leaveService.getAllPendingLeaves());

            model.addAttribute(
                    "allLeaves",
                    leaveService.getAllLeaves());

            model.addAttribute(
                    "pendingLeaveCount",
                    leaveService.countPendingLeaves());

        } catch (Exception e) {

            e.printStackTrace();

            model.addAttribute(
                    "pendingLeaves",
                    new ArrayList<LeaveRequest>());

            model.addAttribute(
                    "allLeaves",
                    new ArrayList<LeaveRequest>());

            model.addAttribute("pendingLeaveCount", 0);
        }

        // Company attendance
        try {

            model.addAttribute(
                    "companyAttendance",
                    attendanceService.getCompanyTodayAttendance());

            model.addAttribute(
                    "totalPresentToday",
                    attendanceService.getPresentCountToday());

            model.addAttribute(
                    "totalLateToday",
                    attendanceService.getLateCountToday());

            model.addAttribute(
                    "totalHalfDayToday",
                    attendanceService.getHalfDayCountToday());

            model.addAttribute(
                    "totalInProgressToday",
                    attendanceService.getInProgressCountToday());

        } catch (Exception e) {

            e.printStackTrace();

            model.addAttribute(
                    "companyAttendance",
                    new ArrayList<Attendance>());

            model.addAttribute("totalPresentToday", 0);
            model.addAttribute("totalLateToday", 0);
            model.addAttribute("totalHalfDayToday", 0);
            model.addAttribute("totalInProgressToday", 0);
        }
    }

    // =====================================================
    // HR PAYROLL DASHBOARD DATA
    // =====================================================


private void loadPayrollDashboardData(Model model) {

    try {

        // Active employees eligible for payroll
        List<Employee> activePayrollEmployees =
                employeeRepository.findAll()
                        .stream()
                        .filter(e -> "ACTIVE".equalsIgnoreCase(e.getStatus()))
                        .filter(e -> e.getDesignation() != null
                                && e.getDesignation() != Designation.CANDIDATE)
                        .filter(e -> e.getBasicSalary() != null
                                && e.getBasicSalary()
                                        .compareTo(BigDecimal.ZERO) > 0)
                        .toList();

        // All generated payroll records
        List<Payroll> allPayrolls =
                payrollService.getAllPayrolls();

        // Summary calculations
        long totalPayrollRecords = allPayrolls.size();

        long paidPayrollCount = allPayrolls.stream()
                .filter(p -> "PAID".equalsIgnoreCase(p.getPaymentStatus()))
                .count();

        long pendingPayrollCount = allPayrolls.stream()
                .filter(p -> !"PAID".equalsIgnoreCase(p.getPaymentStatus()))
                .count();

        BigDecimal totalNetPay = allPayrolls.stream()
                .map(Payroll::getNetPay)
                .filter(amount -> amount != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Send data to HTML
        model.addAttribute("payrollEmployees", activePayrollEmployees);
        model.addAttribute("allPayrolls", allPayrolls);

        model.addAttribute("totalPayrollRecords", totalPayrollRecords);
        model.addAttribute("paidPayrollCount", paidPayrollCount);
        model.addAttribute("pendingPayrollCount", pendingPayrollCount);
        model.addAttribute("totalNetPay", totalNetPay);

    } catch (Exception e) {

        e.printStackTrace();

        model.addAttribute("payrollEmployees", new ArrayList<Employee>());
        model.addAttribute("allPayrolls", new ArrayList<Payroll>());

        model.addAttribute("totalPayrollRecords", 0);
        model.addAttribute("paidPayrollCount", 0);
        model.addAttribute("pendingPayrollCount", 0);
        model.addAttribute("totalNetPay", BigDecimal.ZERO);

        model.addAttribute(
                "payrollError",
                "Could not load payroll information.");
    }
}


    // =====================================================
    // DEFAULT EMPLOYEE / CANDIDATE DASHBOARD DATA
    // =====================================================

    private void loadDefaultDashboardData(Model model) {

        model.addAttribute(
                "pendingRequests",
                new ArrayList<Employee>());

        model.addAttribute(
                "activeEmployees",
                new ArrayList<Employee>());

        model.addAttribute(
                "employeeDirectory",
                new ArrayList<Employee>());

        model.addAttribute("activeEmployeeCount", 0);

        model.addAttribute(
                "pendingLeaves",
                new ArrayList<LeaveRequest>());

        model.addAttribute(
                "allLeaves",
                new ArrayList<LeaveRequest>());

        model.addAttribute("pendingLeaveCount", 0);

        model.addAttribute(
                "companyAttendance",
                new ArrayList<Attendance>());

        model.addAttribute("totalPresentToday", 0);
        model.addAttribute("totalLateToday", 0);
        model.addAttribute("totalHalfDayToday", 0);
        model.addAttribute("totalInProgressToday", 0);
    }

    // =====================================================
    // EMPLOYEE APPLIES FOR LEAVE
    // =====================================================

    @PostMapping("/employee/leave/apply")
    public String applyLeave(
            @RequestParam("leaveType") String leaveType,

            @RequestParam("fromDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fromDate,

            @RequestParam("toDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate toDate,

            @RequestParam("reason") String reason,

            Principal principal,
            RedirectAttributes ra) {

        try {

            Employee employee = getLoggedInEmployee(principal);

            leaveService.applyLeave(
                    employee,
                    leaveType,
                    fromDate,
                    toDate,
                    reason);

            ra.addFlashAttribute(
                    "successMessage",
                    "Your leave request has been submitted successfully.");

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "errorMessage",
                    "Could not apply for leave: " + e.getMessage());
        }

        return "redirect:/dashboard#section-leaves";
    }

    // =====================================================
    // CLOCK IN
    // =====================================================

    @PostMapping("/attendance/clock-in")
    public String clockIn(
            Principal principal,
            RedirectAttributes ra) {

        try {

            Employee employee = getLoggedInEmployee(principal);

            attendanceService.clockIn(employee);

            ra.addFlashAttribute(
                    "successMessage",
                    "Clock-in recorded successfully.");

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "errorMessage",
                    "Clock-in failed: " + e.getMessage());
        }

        return "redirect:/dashboard#section-attendance";
    }

    // =====================================================
    // CLOCK OUT
    // =====================================================

    @PostMapping("/attendance/clock-out")
    public String clockOut(
            Principal principal,
            RedirectAttributes ra) {

        try {

            Employee employee = getLoggedInEmployee(principal);

            attendanceService.clockOut(employee);

            ra.addFlashAttribute(
                    "successMessage",
                    "Clock-out recorded successfully.");
            
        } catch (Exception e) {

            ra.addFlashAttribute(
                    "errorMessage",
                    "Clock-out failed: " + e.getMessage());
        }

        return "redirect:/dashboard#section-attendance";
    }

    // =====================================================
    // APPROVE EMPLOYEE REGISTRATION
    // =====================================================

    @PostMapping("/admin/account/approve/{id}")
    public String approveAccount(
            @PathVariable Long id,
            Principal principal,
            RedirectAttributes ra) {

        try {

            requireHR(principal);

            Employee employee = employeeRepository.findById(id)
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "Employee request not found."));

            if (!"PENDING".equalsIgnoreCase(employee.getStatus())) {
                throw new IllegalArgumentException(
                        "This account has already been reviewed.");
            }

            employee.setStatus("ACTIVE");

            if (employee.getEmpCode() == null
                    || employee.getEmpCode().isBlank()
                    || employee.getEmpCode().startsWith("PND-")) {

                String prefix =
                        employee.getDesignation() == Designation.HR ? "HR-"
                        : employee.getDesignation() == Designation.MANAGER
                                ? "MGR-" : "EMP-";

                employee.setEmpCode(generateEmployeeCode(prefix));
            }

            if (employee.getDateOfJoining() == null) {
                employee.setDateOfJoining(LocalDate.now());
            }

            employeeRepository.save(employee);

            ra.addFlashAttribute(
                    "successMessage",
                    "Employee account approved successfully.");

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "errorMessage",
                    "Could not approve account: " + e.getMessage());
        }

        return "redirect:/dashboard#section-overview";
    }

    // =====================================================
    // REJECT EMPLOYEE REGISTRATION
    // =====================================================

    @PostMapping("/admin/account/reject/{id}")
    public String rejectAccount(
            @PathVariable Long id,
            Principal principal,
            RedirectAttributes ra) {

        try {

            requireHR(principal);

            Employee employee = employeeRepository.findById(id)
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "Employee request not found."));

            if (!"PENDING".equalsIgnoreCase(employee.getStatus())) {
                throw new IllegalArgumentException(
                        "This account has already been reviewed.");
            }

            employee.setStatus("REJECTED");
            employeeRepository.save(employee);

            ra.addFlashAttribute(
                    "warningMessage",
                    "Employee registration rejected.");

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "errorMessage",
                    "Could not reject request: " + e.getMessage());
        }

        return "redirect:/dashboard#section-overview";
    }

    // =====================================================
    // ADD EMPLOYEE
    // =====================================================

    @PostMapping("/admin/employee/add")
    public String addEmployee(
            @RequestParam("firstName") String firstName,
            @RequestParam("lastName") String lastName,
            @RequestParam("email") String email,
            @RequestParam("password") String password,
            @RequestParam("designation") String designationStr,

            @RequestParam(value = "department", defaultValue = "General")
            String department,

            @RequestParam(value = "mobileNo", required = false)
            String mobileNo,
            
            @RequestParam(value = "accountHolderName", required = false)
            String accountHolderName,

            @RequestParam(value = "bankName", required = false)
            String bankName,

            @RequestParam(value = "bankAccount", required = false)
            String bankAccount,

            @RequestParam(value = "ifscCode", required = false)
            String ifscCode,

            @RequestParam(value = "basicSalary", defaultValue = "0")
            String salary,

            Principal principal,
            RedirectAttributes ra) {

        try {

            requireHR(principal);

            String cleanEmail = email.trim().toLowerCase();

            if (employeeRepository.existsByEmail(cleanEmail)) {
                throw new IllegalArgumentException(
                        "An employee with this email already exists.");
            }

            if (password == null || password.isBlank()) {
                throw new IllegalArgumentException(
                        "Password is required.");
            }

            Designation designation =
                    Designation.valueOf(designationStr.trim().toUpperCase());

            if (designation == Designation.CANDIDATE) {
                throw new IllegalArgumentException(
                        "Use candidate registration for candidate accounts.");
            }

            BigDecimal basicSalary = new BigDecimal(salary);

            if (basicSalary.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException(
                        "Salary cannot be negative.");
            }

            Employee employee = new Employee();

            employee.setFirstName(firstName.trim());
            employee.setLastName(lastName.trim());
            employee.setEmail(cleanEmail);

            // Keep passwords encoded for account security.
            employee.setPassword(passwordEncoder.encode(password));

            employee.setDesignation(designation);
            employee.setDepartment(department.trim());
            employee.setMobileNo(mobileNo);
            employee.setAccountHolderName(accountHolderName);
            employee.setBankName(bankName);
            employee.setBankAccount(bankAccount);
            employee.setIfscCode(ifscCode);

            employee.setStatus("ACTIVE");
            employee.setLeaveBalance(12);
            employee.setDateOfJoining(LocalDate.now());
            employee.setBasicSalary(basicSalary);

            String prefix =
                    designation == Designation.HR ? "HR-"
                    : designation == Designation.MANAGER ? "MGR-" : "EMP-";

            employee.setEmpCode(generateEmployeeCode(prefix));

            employeeRepository.save(employee);

            ra.addFlashAttribute(
                    "successMessage",
                    "Employee added successfully.");

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "errorMessage",
                    "Failed to add employee: " + e.getMessage());
        }

        return "redirect:/dashboard#section-employees";
    }

    // =====================================================
    // EDIT EMPLOYEE DETAILS AND SALARY
    // =====================================================

    @PostMapping("/admin/employee/edit")
    public String editEmployee(
            @RequestParam("empId") Long empId,
            @RequestParam("firstName") String firstName,
            @RequestParam("lastName") String lastName,
            @RequestParam("email") String email,

            @RequestParam(value = "department", defaultValue = "General")
            String department,

            @RequestParam("designation") String designationStr,

            @RequestParam(value = "mobileNo", required = false)
            String mobileNo,
            @RequestParam(value = "accountHolderName", required = false)
            String accountHolderName,

            @RequestParam(value = "bankName", required = false)
            String bankName,

            @RequestParam(value = "bankAccount", required = false)
            String bankAccount,

            @RequestParam(value = "ifscCode", required = false)
            String ifscCode,

            @RequestParam(value = "basicSalary", defaultValue = "0")
            String salary,

            @RequestParam(value = "status", defaultValue = "ACTIVE")
            String status,

            Principal principal,
            RedirectAttributes ra) {

        try {

            requireHR(principal);

            Employee employee = employeeRepository.findById(empId)
                    .orElseThrow(() ->
                            new IllegalArgumentException("Employee not found."));

            if (employee.getDesignation() == Designation.CANDIDATE) {
                throw new IllegalArgumentException(
                        "Candidate details cannot be edited here.");
            }

            String cleanEmail = email.trim().toLowerCase();

            employeeRepository.findByEmail(cleanEmail)
                    .ifPresent(existing -> {
                        if (!existing.getId().equals(empId)) {
                            throw new IllegalArgumentException(
                                    "This email is already used by another employee.");
                        }
                    });

            Designation newDesignation =
                    Designation.valueOf(designationStr.trim().toUpperCase());

            if (newDesignation == Designation.CANDIDATE) {
                throw new IllegalArgumentException(
                        "An employee cannot be changed into a candidate here.");
            }

            String cleanStatus = status.trim().toUpperCase();

            if (!List.of("ACTIVE", "INACTIVE").contains(cleanStatus)) {
                throw new IllegalArgumentException(
                        "Status must be ACTIVE or INACTIVE.");
            }

            BigDecimal basicSalary = new BigDecimal(salary);

            if (basicSalary.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException(
                        "Salary cannot be negative.");
            }

            employee.setFirstName(firstName.trim());
            employee.setLastName(lastName.trim());
            employee.setEmail(cleanEmail);
            employee.setDepartment(department.trim());
            employee.setMobileNo(mobileNo);

            employee.setAccountHolderName(accountHolderName);
            employee.setBankName(bankName);
            employee.setBankAccount(bankAccount);
            employee.setIfscCode(ifscCode);

            employee.setDesignation(newDesignation);
            employee.setBasicSalary(basicSalary);
            employee.setStatus(cleanStatus);

            employeeRepository.save(employee);

            ra.addFlashAttribute(
                    "successMessage",
                    "Employee details and salary updated successfully. "
                    + "The change applies to future payroll generation.");

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "errorMessage",
                    "Failed to update employee: " + e.getMessage());
        }

        return "redirect:/dashboard#section-employees";
    }

    // =====================================================
    // DEACTIVATE EMPLOYEE
    // =====================================================

    @PostMapping("/admin/employee/delete/{id}")
    public String deleteEmployee(
            @PathVariable Long id,
            Principal principal,
            RedirectAttributes ra) {

        try {

            requireHR(principal);

            Employee employee = employeeRepository.findById(id)
                    .orElseThrow(() ->
                            new IllegalArgumentException("Employee not found."));

            if (employee.getDesignation() == Designation.CANDIDATE) {
                throw new IllegalArgumentException(
                        "Candidate accounts cannot be managed here.");
            }

            employee.setStatus("INACTIVE");
            employeeRepository.save(employee);

            ra.addFlashAttribute(
                    "successMessage",
                    "Employee deactivated successfully. "
                    + "Existing attendance and payroll history is preserved.");

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "errorMessage",
                    "Could not deactivate employee: " + e.getMessage());
        }

        return "redirect:/dashboard#section-employees";
    }


 // =====================================================
 // ACTIVATE EMPLOYEE
 // =====================================================

 @PostMapping("/admin/employee/activate/{id}")
 public String activateEmployee(
         @PathVariable Long id,
         Principal principal,
         RedirectAttributes ra) {

     try {

         requireHR(principal);

         Employee employee = employeeRepository.findById(id)
                 .orElseThrow(() ->
                         new IllegalArgumentException("Employee not found."));

         if (employee.getDesignation() == Designation.CANDIDATE) {
             throw new IllegalArgumentException(
                     "Candidate accounts cannot be managed here.");
         }

         if ("ACTIVE".equalsIgnoreCase(employee.getStatus())) {
             throw new IllegalArgumentException(
                     "This employee is already active.");
         }

         employee.setStatus("ACTIVE");
         employeeRepository.save(employee);

         ra.addFlashAttribute(
                 "successMessage",
                 "Employee activated successfully.");

     } catch (Exception e) {

         ra.addFlashAttribute(
                 "errorMessage",
                 "Could not activate employee: " + e.getMessage());
     }

     return "redirect:/dashboard#section-employees";
 }


    // =====================================================
    // MANUAL ATTENDANCE OVERRIDE
    // =====================================================

    @PostMapping("/admin/attendance/override")
    public String overrideAttendance(
            @RequestParam("empId") Long empId,

            @RequestParam("date")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date,

            @RequestParam(value = "checkIn", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime checkIn,

            @RequestParam(value = "checkOut", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
            LocalTime checkOut,

            @RequestParam("status") String status,

            @RequestParam(value = "notes", required = false)
            String notes,

            Principal principal,
            RedirectAttributes ra) {

        try {

            requireHROrManager(principal);

            attendanceService.markManualAttendance(
                    empId,
                    date,
                    checkIn,
                    checkOut,
                    status,
                    notes);

            ra.addFlashAttribute(
                    "successMessage",
                    "Attendance updated successfully.");

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "errorMessage",
                    "Failed to update attendance: " + e.getMessage());
        }

        return "redirect:/dashboard#section-attendance";
    }

    // =====================================================
    // APPROVE LEAVE
    // =====================================================

    @PostMapping("/admin/leave/approve/{id}")
    public String approveLeave(
            @PathVariable Long id,

            @RequestParam(value = "remarks", required = false)
            String remarks,

            Principal principal,
            RedirectAttributes ra) {

        try {

            Employee reviewer = requireHROrManager(principal);

            String reviewerName = reviewer.getFirstName()
                    + " " + reviewer.getLastName();

            leaveService.approveLeave(id, reviewerName, remarks);

            ra.addFlashAttribute(
                    "successMessage",
                    "Leave request approved successfully.");

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "errorMessage",
                    "Could not approve leave: " + e.getMessage());
        }

        return "redirect:/dashboard#section-leaves";
    }

    // =====================================================
    // REJECT LEAVE
    // =====================================================

    @PostMapping("/admin/leave/reject/{id}")
    public String rejectLeave(
            @PathVariable Long id,

            @RequestParam(value = "remarks", required = false)
            String remarks,

            Principal principal,
            RedirectAttributes ra) {

        try {

            Employee reviewer = requireHROrManager(principal);

            String reviewerName = reviewer.getFirstName()
                    + " " + reviewer.getLastName();

            leaveService.rejectLeave(id, reviewerName, remarks);

            ra.addFlashAttribute(
                    "warningMessage",
                    "Leave request rejected.");

        } catch (Exception e) {

            ra.addFlashAttribute(
                    "errorMessage",
                    "Could not reject leave: " + e.getMessage());
        }

        return "redirect:/dashboard#section-leaves";
    }

    // =====================================================
    // EMPLOYEE CODE GENERATOR
    // =====================================================

    private String generateEmployeeCode(String prefix) {

        return prefix
                + UUID.randomUUID()
                        .toString()
                        .substring(0, 8)
                        .toUpperCase();
    }
    
 // =====================================================
 // RECRUITMENT DASHBOARD DATA
 // =====================================================

 private void loadRecruitmentData(Model model) {

     try {

         List<JobApplication> applications =
                 jobApplicationService.getAllApplications();

         List<JobOpening> recruitmentJobs =
                 jobOpeningRepository.findAll();

         long totalApplicants = applications.size();

         long inProcessCount = applications.stream()
                 .filter(app ->
                         "APPLIED".equalsIgnoreCase(app.getStatus())
                         || "SHORTLISTED".equalsIgnoreCase(app.getStatus()))
                 .count();

         long interviewScheduledCount = applications.stream()
                 .filter(app ->
                         "INTERVIEW SCHEDULED".equalsIgnoreCase(app.getStatus()))
                 .count();

         long selectedCount = applications.stream()
                 .filter(app ->
                         "SELECTED".equalsIgnoreCase(app.getStatus()))
                 .count();

         model.addAttribute("jobApplications", applications);
         model.addAttribute("recruitmentJobs", recruitmentJobs);

         model.addAttribute("totalApplicants", totalApplicants);
         model.addAttribute("inProcessCount", inProcessCount);
         model.addAttribute("interviewScheduledCount", interviewScheduledCount);
         model.addAttribute("selectedCount", selectedCount);

     } catch (Exception e) {

         e.printStackTrace();

         model.addAttribute("jobApplications", new ArrayList<JobApplication>());
         model.addAttribute("recruitmentJobs", new ArrayList<JobOpening>());

         model.addAttribute("totalApplicants", 0);
         model.addAttribute("inProcessCount", 0);
         model.addAttribute("interviewScheduledCount", 0);
         model.addAttribute("selectedCount", 0);

         model.addAttribute(
                 "recruitmentError",
                 "Could not load recruitment applications.");
     }
 }
}