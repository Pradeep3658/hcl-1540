package org.example.service;

import org.example.dto.AttendanceRequest;
import org.example.model.AttendanceStatus;
import org.example.repository.AttendanceRepository;
import org.example.repository.EmployeeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AttendanceServiceTest {

    private final AttendanceRepository attendanceRepository = mock(AttendanceRepository.class);
    private final EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
    private final AttendanceService service = new AttendanceService(attendanceRepository, employeeRepository);

    @Test
    void rejectsAttendanceWhenRequiredFieldsAreMissing() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.createAttendance(new AttendanceRequest(null, null, null, null, null)));

        assertEquals(400, error.getStatusCode().value());
        verify(employeeRepository, never()).findById(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void rejectsDuplicateEmployeeDatePair() {
        var date = LocalDate.of(2026, 12, 1);
        when(employeeRepository.findById(7L)).thenReturn(java.util.Optional.of(new org.example.model.Employee()));
        when(attendanceRepository.existsByEmployeeIdAndAttendanceDate(7L, date)).thenReturn(true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.createAttendance(new AttendanceRequest(7L, date, AttendanceStatus.PRESENT, null, null)));

        assertEquals(409, error.getStatusCode().value());
        verify(attendanceRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }
}
