
package com.campus.controller;

import com.campus.dto.PayrollDTO;
import com.campus.service.PayrollService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payroll")
public class PayrollController {

    private final PayrollService payrollService;

    // Constructor Injection
    public PayrollController(PayrollService payrollService) {
        this.payrollService = payrollService;
    }

    // Generate Normal Payroll
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public ResponseEntity<PayrollDTO> generatePayroll(
            @RequestBody PayrollDTO payrollDTO) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(payrollService.generatePayroll(payrollDTO));
    }

    // Generate Attendance Based Payroll
    @PostMapping("/attendance-based")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public ResponseEntity<PayrollDTO> generateAttendanceBasedPayroll(
            @RequestBody PayrollDTO payrollDTO) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(payrollService.generateAttendanceBasedPayroll(payrollDTO));
    }

    // Get All Payroll Records
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public ResponseEntity<List<PayrollDTO>> getAllPayrolls() {

        return ResponseEntity.ok(
                payrollService.getAllPayrolls());
    }

    // Get Payroll By ID
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR') or @payrollOwnership.ownsPayroll(authentication,#id)")
    public ResponseEntity<PayrollDTO> getPayrollById(
            @PathVariable("id") Long id) {

        return ResponseEntity.ok(
                payrollService.getPayrollById(id));
    }

    // Get Payroll By Employee ID
    @GetMapping("/employee/{employeeId}")
    @PreAuthorize("hasAnyRole('ADMIN','HR') or @payrollOwnership.ownsEmployee(authentication,#employeeId)")
    public ResponseEntity<List<PayrollDTO>> getPayrollByEmployeeId(
            @PathVariable("employeeId") Long employeeId) {

        return ResponseEntity.ok(
                payrollService.getPayrollByEmployeeId(employeeId));
    }

    // Get Monthly Payroll
    @GetMapping("/monthly")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public ResponseEntity<List<PayrollDTO>> getMonthlyPayroll(
            @RequestParam("month") Integer month,
            @RequestParam("year") Integer year) {

        return ResponseEntity.ok(
                payrollService.getPayrollByMonthAndYear(month, year));
    }

    // Delete Payroll
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public ResponseEntity<Void> deletePayroll(
            @PathVariable("id") Long id) {

        payrollService.deletePayroll(id);

        return ResponseEntity.noContent().build();
    }

    // Check Attendance Service Communication
    @GetMapping("/attendance-health")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public ResponseEntity<Map<String, Object>> checkAttendanceService() {

        return ResponseEntity.ok(
                payrollService.checkAttendanceService());
    }
}
