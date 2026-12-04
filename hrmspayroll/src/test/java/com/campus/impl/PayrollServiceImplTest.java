package com.campus.impl;

import com.campus.client.AttendanceClient;
import com.campus.dto.PayrollDTO;
import com.campus.entity.Payroll;
import com.campus.repository.PayrollRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PayrollServiceImplTest {

    private final PayrollRepository payrollRepository = mock(PayrollRepository.class);
    private final AttendanceClient attendanceClient = mock(AttendanceClient.class);
    private final PayrollServiceImpl service = new PayrollServiceImpl(payrollRepository, attendanceClient);

    @Test
    void calculatesNetSalaryOnTheServer() {
        when(payrollRepository.save(any(Payroll.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var request = new PayrollDTO(null, 4L, new BigDecimal("1000.00"),
                new BigDecimal("100.00"), new BigDecimal("50.00"),
                new BigDecimal("999999.00"), 12, 2026);

        PayrollDTO result = service.generatePayroll(request);

        assertEquals(new BigDecimal("1050.00"), result.getNetSalary());
        verify(attendanceClient, never()).getAttendanceByEmployee(any());
    }

    @Test
    void rejectsPayrollWithNegativeNetSalary() {
        var request = new PayrollDTO(null, 4L, new BigDecimal("100.00"),
                BigDecimal.ZERO, new BigDecimal("101.00"), null, 12, 2026);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.generatePayroll(request));

        assertEquals(400, error.getStatusCode().value());
        verify(payrollRepository, never()).save(any(Payroll.class));
    }
}
