package com.human_resource.service;

import com.human_resource.entity.Attendance;
import com.human_resource.entity.Employee;
import com.human_resource.repository.AttendanceRepository;
import com.human_resource.repository.EmployeeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Service
public class AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final EmployeeRepository employeeRepository;

    // Keka Rule Constants
    private static final LocalTime SHIFT_START_LIMIT = LocalTime.of(9, 30); // Late if after 09:30 AM
    private static final double FULL_DAY_HOURS = 8.0;                       // >= 8 hours = PRESENT
    private static final double HALF_DAY_HOURS = 4.0;                       // 4 to 8 hours = HALF_DAY

    public AttendanceService(AttendanceRepository attendanceRepository, EmployeeRepository employeeRepository) {
        this.attendanceRepository = attendanceRepository;
        this.employeeRepository = employeeRepository;
    }

    /**
     * KEKA WEB CLOCK-IN
     * Registers check-in time and automatically applies a Late Mark if after 09:30 AM.
     */
    @Transactional
    public Attendance clockIn(Employee employee) {
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();

        Optional<Attendance> existing = attendanceRepository.findByEmployeeAndDate(employee, today);
        if (existing.isPresent()) {
            return existing.get(); // Already clocked in today
        }

        Attendance attendance = new Attendance();
        attendance.setEmployee(employee);
        attendance.setDate(today);
        attendance.setCheckInTime(now);
        attendance.setStatus("IN_PROGRESS");

        // Keka Late Mark rule
        if (now.isAfter(SHIFT_START_LIMIT)) {
            attendance.setLateMark(true);
            attendance.setNotes("Late check-in recorded after 09:30 AM");
        } else {
            attendance.setLateMark(false);
            attendance.setNotes("On-time check-in");
        }

        return attendanceRepository.save(attendance);
    }

    /**
     * KEKA WEB CLOCK-OUT & AUTOMATED ATTENDANCE CALCULATION
     * Total Hours = CheckOut - CheckIn
     * Hours >= 8.0  -> PRESENT (Full Day)
     * Hours >= 4.0  -> HALF_DAY
     * Hours < 4.0   -> ABSENT
     */
    @Transactional
    public Attendance clockOut(Employee employee) {
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();

        Attendance attendance = attendanceRepository.findByEmployeeAndDate(employee, today)
                .orElseThrow(() -> new IllegalStateException("You have not clocked in today."));

        attendance.setCheckOutTime(now);

        // Calculate hours worked
        Duration duration = Duration.between(attendance.getCheckInTime(), now);
        double hoursWorked = Math.round((duration.toMinutes() / 60.0) * 100.0) / 100.0;
        attendance.setTotalHours(hoursWorked);

        // Automated Keka Status Rule
        if (hoursWorked >= FULL_DAY_HOURS) {
            attendance.setStatus("PRESENT");
        } else if (hoursWorked >= HALF_DAY_HOURS) {
            attendance.setStatus("HALF_DAY");
        } else {
            attendance.setStatus("ABSENT");
        }

        return attendanceRepository.save(attendance);
    }

    /**
     * Get attendance record for the current logged-in employee today
     */
    public Optional<Attendance> getTodayAttendance(Employee employee) {
        return attendanceRepository.findByEmployeeAndDate(employee, LocalDate.now());
    }

    /**
     * Get all company attendance records for today (for HR view)
     */
    public List<Attendance> getCompanyTodayAttendance() {
        return attendanceRepository.findByDate(LocalDate.now());
    }

    /**
     * Get attendance history for an employee
     */
    public List<Attendance> getEmployeeHistory(Employee employee) {
        return attendanceRepository.findByEmployeeOrderByDateDesc(employee);
    }

    /**
     * HR Manual Override / Regularization (Adjust status, check-in, check-out)
     */
    @Transactional
    public void markManualAttendance(Long empId, LocalDate date, LocalTime checkIn, LocalTime checkOut, String status, String notes) {
        Employee employee = employeeRepository.findById(empId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found with ID: " + empId));

        Attendance attendance = attendanceRepository.findByEmployeeAndDate(employee, date)
                .orElseGet(() -> {
                    Attendance newAtt = new Attendance();
                    newAtt.setEmployee(employee);
                    newAtt.setDate(date);
                    return newAtt;
                });

        attendance.setCheckInTime(checkIn);
        attendance.setCheckOutTime(checkOut);
        attendance.setStatus(status);
        attendance.setNotes(notes != null ? notes : "Regularized by HR");

        if (checkIn != null && checkOut != null) {
            Duration duration = Duration.between(checkIn, checkOut);
            attendance.setTotalHours(Math.round((duration.toMinutes() / 60.0) * 100.0) / 100.0);
        }

        attendanceRepository.save(attendance);
    }

    // Keka Metric Counters
    public long getPresentCountToday() {
        return attendanceRepository.countByDateAndStatus(LocalDate.now(), "PRESENT");
    }

    public long getLateCountToday() {
        return attendanceRepository.countByDateAndLateMarkTrue(LocalDate.now());
    }

    public long getHalfDayCountToday() {
        return attendanceRepository.countByDateAndStatus(LocalDate.now(), "HALF_DAY");
    }

    public long getInProgressCountToday() {
        return attendanceRepository.countByDateAndStatus(LocalDate.now(), "IN_PROGRESS");
    }
}