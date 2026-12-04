package com.campus.service;

import com.campus.dto.PayrollDTO;

import java.util.List;
import java.util.Map;

public interface PayrollService {

    PayrollDTO generatePayroll(PayrollDTO payrollDTO);

    // Attendance-based salary generation
    PayrollDTO generateAttendanceBasedPayroll(PayrollDTO payrollDTO);

    List<PayrollDTO> getAllPayrolls();

    PayrollDTO getPayrollById(Long id);

    List<PayrollDTO> getPayrollByEmployeeId(Long employeeId);

    List<PayrollDTO> getPayrollByMonthAndYear(
            Integer month, Integer year);

    void deletePayroll(Long id);

    Map<String, Object> checkAttendanceService();
}