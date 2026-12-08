
package com.human_resource.service;

import com.human_resource.dto.SignupRequest;
import com.human_resource.entity.Designation;
import com.human_resource.entity.Employee;
import com.human_resource.repository.EmployeeRepository;

import com.human_resource.entity.Candidate;
import com.human_resource.repository.CandidateRepository;


import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;
    private final CandidateRepository candidateRepository;

    public EmployeeService(
            EmployeeRepository employeeRepository,
            CandidateRepository candidateRepository,
            PasswordEncoder passwordEncoder) {

        this.employeeRepository = employeeRepository;
        this.candidateRepository = candidateRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // ==========================================
    // 1. CANDIDATE REGISTRATION
    // ==========================================

    @Transactional
    public void registerCandidate(SignupRequest request) {

        saveRegistration(
                request,
                Designation.CANDIDATE,
                "ACTIVE",
                "CAN-"
        );
    }

    // ==========================================
    // 2. EMPLOYEE REGISTRATION REQUEST
    // ==========================================

    @Transactional
    public void registerEmployeeRequest(SignupRequest request) {

        saveRegistration(
                request,
                Designation.EMPLOYEE,
                "PENDING",
                "PND-"
        );
    }

    // ==========================================
    // 3. EXISTING EMPLOYEE REGISTRATION
    // Kept for compatibility with existing code
    // ==========================================

    @Transactional
    public void registerEmployee(SignupRequest request) {

        if (request == null || request.getRole() == null) {
            throw new IllegalArgumentException(
                    "Please select a signup role."
            );
        }

        String role = request.getRole().trim().toUpperCase();

        Designation designation;

        try {
            designation = Designation.valueOf(role);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Invalid designation selected."
            );
        }

        if (designation == Designation.CANDIDATE) {

            saveRegistration(
                    request,
                    Designation.CANDIDATE,
                    "ACTIVE",
                    "CAN-"
            );

        } else if (designation == Designation.EMPLOYEE) {

            saveRegistration(
                    request,
                    Designation.EMPLOYEE,
                    "PENDING",
                    "PND-"
            );

        } else {

            throw new IllegalArgumentException(
                    "Only Employee and Candidate registration are allowed."
            );
        }
    }

    // ==========================================
    // 4. COMMON REGISTRATION METHOD
    // ==========================================

    private void saveRegistration(
            SignupRequest request,
            Designation designation,
            String status,
            String employeeCodePrefix) {

        // Check empty request

        if (request == null) {
            throw new IllegalArgumentException(
                    "Registration details are required."
            );
        }

        // Validate first name

        if (request.getFirstName() == null
                || request.getFirstName().trim().isEmpty()) {

            throw new IllegalArgumentException(
                    "First name is required."
            );
        }

        // Validate last name

        if (request.getLastName() == null
                || request.getLastName().trim().isEmpty()) {

            throw new IllegalArgumentException(
                    "Last name is required."
            );
        }

        // Validate email

        if (request.getEmail() == null
                || request.getEmail().trim().isEmpty()) {

            throw new IllegalArgumentException(
                    "Email is required."
            );
        }

        String email = request.getEmail()
                .trim()
                .toLowerCase();

        // Check duplicate email

        if (employeeRepository.existsByEmail(email)) {

            throw new IllegalArgumentException(
                    "An account with this email already exists."
            );
        }

        // Validate password

        if (request.getPassword() == null
                || request.getPassword().isBlank()) {

            throw new IllegalArgumentException(
                    "Password is required."
            );
        }

        // Validate confirm password

        if (request.getConfirmPassword() == null
                || !request.getPassword().equals(
                        request.getConfirmPassword())) {

            throw new IllegalArgumentException(
                    "Passwords do not match."
            );
        }

        // ==========================================
        // CREATE EMPLOYEE OBJECT
        // ==========================================

        Employee employee = new Employee();

        employee.setFirstName(
                request.getFirstName().trim()
        );

        employee.setLastName(
                request.getLastName().trim()
        );

        employee.setEmail(email);

        // Encrypt password before storing

        employee.setPassword(
                passwordEncoder.encode(request.getPassword())
        );

        // Set designation

        employee.setDesignation(designation);

        // Generate unique employee/candidate code

        employee.setEmpCode(
                employeeCodePrefix
                        + UUID.randomUUID()
                                .toString()
                                .substring(0, 8)
                                .toUpperCase()
        );

        // Default employee information

        employee.setDepartment("General");

        employee.setBasicSalary(BigDecimal.ZERO);

        employee.setLeaveBalance(12);

        // Set account status

        employee.setStatus(status);

        // Joining date will be assigned when applicable

        employee.setDateOfJoining(null);

        // ==========================================
        // SAVE INTO MYSQL DATABASE
        // ==========================================

        Employee savedEmployee = employeeRepository.save(employee);
     // Create candidate profile only for candidate registration

        if (designation == Designation.CANDIDATE) {

            Candidate candidate = new Candidate();

            candidate.setCandidateName(
                    employee.getFirstName() + " " + employee.getLastName()
            );

            candidate.setEmail(employee.getEmail());
            candidate.setMobileNo(employee.getMobileNo());

            candidate.setStatus("REGISTERED");

            candidate.setRegisteredDate(java.time.LocalDate.now());

            candidateRepository.save(candidate);
        }

        System.out.println(
                designation + " registration successful. ID: "
                        + savedEmployee.getId()
        );
    }
}
