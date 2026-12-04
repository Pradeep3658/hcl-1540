
package com.campus.impl;

import com.campus.client.AttendanceClient;
import com.campus.dto.AttendanceDTO;
import com.campus.dto.PayrollDTO;
import com.campus.entity.Payroll;
import com.campus.repository.PayrollRepository;
import com.campus.service.PayrollService;

import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

@Service
public class PayrollServiceImpl implements PayrollService {

    private final PayrollRepository payrollRepository;
    private final AttendanceClient attendanceClient;

    private static final int WORKING_DAYS = 26;

    // Constructor Injection
    public PayrollServiceImpl(
            PayrollRepository payrollRepository,
            AttendanceClient attendanceClient) {

        this.payrollRepository = payrollRepository;
        this.attendanceClient = attendanceClient;
    }

    // Generate Normal Payroll
    @Override
    public PayrollDTO generatePayroll(PayrollDTO payrollDTO) {

        BigDecimal basicSalary = payrollDTO.getBasicSalary();

        BigDecimal bonus = payrollDTO.getBonus() != null
                ? payrollDTO.getBonus() : BigDecimal.ZERO;

        BigDecimal deductions = payrollDTO.getDeductions() != null
                ? payrollDTO.getDeductions() : BigDecimal.ZERO;

        if (basicSalary == null || basicSalary.signum() < 0
                || bonus.signum() < 0 || deductions.signum() < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid salary details");
        }

        if (payrollDTO.getEmployeeId() == null
                || payrollDTO.getMonth() == null
                || payrollDTO.getMonth() < 1
                || payrollDTO.getMonth() > 12
                || payrollDTO.getYear() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid employee or payroll period");
        }

        BigDecimal netSalary = basicSalary
                .add(bonus)
                .subtract(deductions);

        if (netSalary.signum() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Net salary cannot be negative");
        }

        Payroll payroll = new Payroll();

        payroll.setEmployeeId(payrollDTO.getEmployeeId());
        payroll.setBasicSalary(basicSalary);
        payroll.setBonus(bonus);
        payroll.setDeductions(deductions);
        payroll.setNetSalary(netSalary);
        payroll.setMonth(payrollDTO.getMonth());
        payroll.setYear(payrollDTO.getYear());

        Payroll savedPayroll = payrollRepository.save(payroll);

        return convertToDTO(savedPayroll);
    }

    // Generate Attendance Based Payroll
    @Override
    public PayrollDTO generateAttendanceBasedPayroll(
            PayrollDTO payrollDTO) {

        Long employeeId = payrollDTO.getEmployeeId();
        Integer month = payrollDTO.getMonth();
        Integer year = payrollDTO.getYear();

        BigDecimal basicSalary = payrollDTO.getBasicSalary();

        BigDecimal bonus = payrollDTO.getBonus() != null
                ? payrollDTO.getBonus() : BigDecimal.ZERO;

        BigDecimal existingDeductions =
                payrollDTO.getDeductions() != null
                        ? payrollDTO.getDeductions() : BigDecimal.ZERO;

        // Validate Input
        if (employeeId == null || employeeId <= 0
                || month == null || month < 1 || month > 12
                || year == null || year <= 0
                || basicSalary == null
                || basicSalary.signum() < 0
                || bonus.signum() < 0
                || existingDeductions.signum() < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid payroll details");
        }

        // Fetch Attendance Using Feign Client
        List<AttendanceDTO> attendanceRecords =
                attendanceClient.getAttendanceByEmployee(employeeId);

        // Filter Attendance By Month and Year
        List<AttendanceDTO> monthlyAttendance =
                attendanceRecords.stream()
                        .filter(record ->
                                record.attendanceDate() != null
                                        && record.attendanceDate()
                                        .getMonthValue() == month
                                        && record.attendanceDate()
                                        .getYear() == year)
                        .toList();

        // Count Present Days
        long presentDays = monthlyAttendance.stream()
                .filter(record ->
                        "PRESENT".equalsIgnoreCase(record.status()))
                .count();

        // Count Absent Days
        long absentDays = monthlyAttendance.stream()
                .filter(record ->
                        "ABSENT".equalsIgnoreCase(record.status()))
                .count();

        // Count Leave Days
        long leaveDays = monthlyAttendance.stream()
                .filter(record ->
                        "LEAVE".equalsIgnoreCase(record.status()))
                .count();

        long totalDays = presentDays + absentDays + leaveDays;

        long uniqueDates = monthlyAttendance.stream()
                .map(AttendanceDTO::attendanceDate)
                .distinct()
                .count();

        // Validate Complete Monthly Attendance
        if (totalDays != WORKING_DAYS
                || uniqueDates != WORKING_DAYS
                || monthlyAttendance.size() != WORKING_DAYS) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Expected 26 valid and unique attendance records");
        }

        // Calculate Attendance Deduction
        BigDecimal attendanceDeduction = basicSalary
                .multiply(BigDecimal.valueOf(absentDays))
                .divide(
                        BigDecimal.valueOf(WORKING_DAYS),
                        2,
                        RoundingMode.HALF_UP
                );

        // Calculate Total Deductions
        BigDecimal totalDeductions =
                existingDeductions.add(attendanceDeduction);

        // Prepare Payroll DTO
        PayrollDTO calculatedPayroll = new PayrollDTO();

        calculatedPayroll.setEmployeeId(employeeId);
        calculatedPayroll.setBasicSalary(basicSalary);
        calculatedPayroll.setBonus(bonus);
        calculatedPayroll.setDeductions(totalDeductions);
        calculatedPayroll.setMonth(month);
        calculatedPayroll.setYear(year);

        // Generate and Save Final Payroll
        return generatePayroll(calculatedPayroll);
    }

    // Get All Payroll Records
    @Override
    public List<PayrollDTO> getAllPayrolls() {

        return payrollRepository.findAll()
                .stream()
                .map(this::convertToDTO)
                .toList();
    }

    // Get Payroll By ID
    @Override
    public PayrollDTO getPayrollById(Long id) {

        Payroll payroll = payrollRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Payroll not found"));

        return convertToDTO(payroll);
    }

    // Get Payroll By Employee ID
    @Override
    public List<PayrollDTO> getPayrollByEmployeeId(
            Long employeeId) {

        return payrollRepository.findByEmployeeId(employeeId)
                .stream()
                .map(this::convertToDTO)
                .toList();
    }

    // Get Payroll By Month and Year
    @Override
    public List<PayrollDTO> getPayrollByMonthAndYear(
            Integer month, Integer year) {

        return payrollRepository.findByMonthAndYear(month, year)
                .stream()
                .map(this::convertToDTO)
                .toList();
    }

    // Delete Payroll
    @Override
    public void deletePayroll(Long id) {

        if (!payrollRepository.existsById(id)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Payroll not found");
        }

        payrollRepository.deleteById(id);
    }

    // Check Attendance Service
    @Override
    public Map<String, Object> checkAttendanceService() {

        return attendanceClient.checkHealth();
    }

    // Convert Entity to DTO
    private PayrollDTO convertToDTO(Payroll payroll) {

        PayrollDTO dto = new PayrollDTO();

        dto.setId(payroll.getId());
        dto.setEmployeeId(payroll.getEmployeeId());
        dto.setBasicSalary(payroll.getBasicSalary());
        dto.setBonus(payroll.getBonus());
        dto.setDeductions(payroll.getDeductions());
        dto.setNetSalary(payroll.getNetSalary());
        dto.setMonth(payroll.getMonth());
        dto.setYear(payroll.getYear());

        return dto;
    }
}
