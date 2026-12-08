
package com.human_resource.service;

import com.human_resource.entity.Employee;
import com.human_resource.entity.LeaveRequest;
import com.human_resource.repository.EmployeeRepository;
import com.human_resource.repository.LeaveRequestRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

@Service
public class LeaveService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final EmployeeRepository employeeRepository;

    public LeaveService(
            LeaveRequestRepository leaveRequestRepository,
            EmployeeRepository employeeRepository) {

        this.leaveRequestRepository = leaveRequestRepository;
        this.employeeRepository = employeeRepository;
    }

    // ==========================================
    // EMPLOYEE APPLIES FOR LEAVE
    // ==========================================

    @Transactional
    public void applyLeave(
            Employee employee,
            String leaveType,
            LocalDate fromDate,
            LocalDate toDate,
            String reason) {

        if (employee == null) {
            throw new IllegalArgumentException("Employee not found.");
        }

        if (!"ACTIVE".equalsIgnoreCase(employee.getStatus())) {
            throw new IllegalArgumentException(
                    "Only active employees can apply for leave.");
        }

        if (fromDate == null || toDate == null) {
            throw new IllegalArgumentException(
                    "Please select both leave dates.");
        }

        if (fromDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "You cannot apply for leave for a past date.");
        }

        if (fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException(
                    "From date cannot be after To date.");
        }

        Set<String> validLeaveTypes = Set.of(
                "SICK",
                "CASUAL",
                "ANNUAL",
                "EMERGENCY"
        );

        if (leaveType == null ||
                !validLeaveTypes.contains(leaveType.trim().toUpperCase())) {

            throw new IllegalArgumentException(
                    "Please select a valid leave type.");
        }

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(
                    "Please enter the reason for leave.");
        }

        if (reason.trim().length() > 500) {
            throw new IllegalArgumentException(
                    "Reason cannot exceed 500 characters.");
        }

        long days = ChronoUnit.DAYS.between(fromDate, toDate) + 1;

        int availableBalance = employee.getLeaveBalance() != null
                ? employee.getLeaveBalance()
                : 0;

        if (availableBalance < days) {
            throw new IllegalArgumentException(
                    "Insufficient leave balance. You have "
                            + availableBalance + " days left.");
        }

        LeaveRequest request = new LeaveRequest();

        request.setEmployee(employee);
        request.setLeaveType(leaveType.trim().toUpperCase());
        request.setFromDate(fromDate);
        request.setToDate(toDate);
        request.setTotalDays((int) days);
        request.setReason(reason.trim());
        request.setStatus("PENDING");
        request.setAppliedOn(LocalDate.now());

        LeaveRequest savedRequest = leaveRequestRepository.save(request);

        System.out.println("========== LEAVE APPLICATION SAVED ==========");
        System.out.println("Leave ID: " + savedRequest.getId());
        System.out.println("Employee ID: " + employee.getId());
        System.out.println("Employee Email: " + employee.getEmail());
        System.out.println("Leave Type: " + savedRequest.getLeaveType());
        System.out.println("Status: " + savedRequest.getStatus());
        System.out.println("=============================================");
    }

    // ==========================================
    // HR / MANAGER APPROVES LEAVE
    // ==========================================

    @Transactional
    public void approveLeave(
            Long leaveId,
            String reviewerName,
            String remarks) {

        LeaveRequest leave = leaveRequestRepository.findById(leaveId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Leave request not found."));

        if (!"PENDING".equalsIgnoreCase(leave.getStatus())) {
            throw new IllegalArgumentException(
                    "This leave has already been reviewed.");
        }

        Employee employee = leave.getEmployee();

        int currentBalance = employee.getLeaveBalance() != null
                ? employee.getLeaveBalance()
                : 0;

        int requestedDays = leave.getTotalDays() != null
                ? leave.getTotalDays()
                : 0;

        if (requestedDays <= 0 || currentBalance < requestedDays) {
            throw new IllegalArgumentException(
                    "Insufficient leave balance. Current balance: "
                            + currentBalance + " days.");
        }

        // Deduct leave balance only after approval.
        employee.setLeaveBalance(currentBalance - requestedDays);
        employeeRepository.save(employee);

        leave.setStatus("APPROVED");
        leave.setReviewedBy(reviewerName);
        leave.setReviewRemarks(
                remarks != null && !remarks.isBlank()
                        ? remarks.trim()
                        : "Approved"
        );
        leave.setReviewedOn(LocalDate.now());

        leaveRequestRepository.save(leave);

        System.out.println("Leave approved successfully. ID: " + leaveId);
    }

    // ==========================================
    // HR / MANAGER REJECTS LEAVE
    // ==========================================

    @Transactional
    public void rejectLeave(
            Long leaveId,
            String reviewerName,
            String remarks) {

        LeaveRequest leave = leaveRequestRepository.findById(leaveId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Leave request not found."));

        if (!"PENDING".equalsIgnoreCase(leave.getStatus())) {
            throw new IllegalArgumentException(
                    "This leave has already been reviewed.");
        }

        // Do not deduct leave balance for rejected requests.
        leave.setStatus("REJECTED");
        leave.setReviewedBy(reviewerName);
        leave.setReviewRemarks(
                remarks != null && !remarks.isBlank()
                        ? remarks.trim()
                        : "Rejected"
        );
        leave.setReviewedOn(LocalDate.now());

        leaveRequestRepository.save(leave);

        System.out.println("Leave rejected successfully. ID: " + leaveId);
    }

    // ==========================================
    // GET ALL PENDING LEAVE REQUESTS
    // ==========================================

    public List<LeaveRequest> getAllPendingLeaves() {

        List<LeaveRequest> leaves =
                leaveRequestRepository
                        .findByStatusOrderByAppliedOnDesc("PENDING");

        System.out.println("\n========== PENDING LEAVES ==========");
        System.out.println("Pending leave count: " + leaves.size());

        for (LeaveRequest leave : leaves) {
            System.out.println(
                    "Leave ID: " + leave.getId()
                    + " | Employee: " + leave.getEmployee().getEmail()
                    + " | Status: " + leave.getStatus()
            );
        }

        System.out.println("====================================\n");

        return leaves;
    }

    // ==========================================
    // GET ALL LEAVE REQUESTS
    // ==========================================

    public List<LeaveRequest> getAllLeaves() {

        List<LeaveRequest> leaves =
                leaveRequestRepository.findAllByOrderByAppliedOnDesc();

        System.out.println("\n========== ALL LEAVES ==========");
        System.out.println("Total leave count: " + leaves.size());

        for (LeaveRequest leave : leaves) {
            System.out.println(
                    "Leave ID: " + leave.getId()
                    + " | Employee: " + leave.getEmployee().getEmail()
                    + " | Status: " + leave.getStatus()
            );
        }

        System.out.println("================================\n");

        return leaves;
    }

    // ==========================================
    // GET EMPLOYEE LEAVE HISTORY
    // ==========================================

    public List<LeaveRequest> getMyLeaves(Employee employee) {

        if (employee == null) {
            System.out.println("Employee is NULL while retrieving leaves.");
            return List.of();
        }

        List<LeaveRequest> leaves =
                leaveRequestRepository
                        .findByEmployeeOrderByAppliedOnDesc(employee);

        System.out.println("\n========== EMPLOYEE LEAVES ==========");
        System.out.println("Employee Email: " + employee.getEmail());
        System.out.println("Employee ID: " + employee.getId());
        System.out.println("Leave count: " + leaves.size());

        for (LeaveRequest leave : leaves) {
            System.out.println(
                    "Leave ID: " + leave.getId()
                    + " | Leave Type: " + leave.getLeaveType()
                    + " | Status: " + leave.getStatus()
            );
        }

        System.out.println("=====================================\n");

        return leaves;
    }

    // ==========================================
    // COUNT PENDING LEAVE REQUESTS
    // ==========================================

    public long countPendingLeaves() {

        long count = leaveRequestRepository.countByStatus("PENDING");

        System.out.println("Pending leave count from database: " + count);

        return count;
    }
}
