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
        verify(employeeRepository, never()).findByIdAndWorkspaceId(org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void rejectsDuplicateEmployeeDatePair() {
        var date = LocalDate.of(2026, 12, 1);
        when(employeeRepository.findByIdAndWorkspaceId(7L, "legacy")).thenReturn(java.util.Optional.of(new org.example.model.Employee()));
        when(attendanceRepository.existsByEmployeeIdAndAttendanceDateAndWorkspaceId(7L, date, "legacy")).thenReturn(true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.createAttendance(new AttendanceRequest(7L, date, AttendanceStatus.PRESENT, null, null)));

        assertEquals(409, error.getStatusCode().value());
        verify(attendanceRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsCheckOutBeforeCheckIn() {
        var request = new AttendanceRequest(7L, LocalDate.of(2026, 12, 5),
                AttendanceStatus.PRESENT, java.time.LocalTime.of(9, 0), java.time.LocalTime.of(6, 0));
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.createAttendance(request));
        assertEquals(400, error.getStatusCode().value());
        org.junit.jupiter.api.Assertions.assertTrue(error.getReason().contains("at or after"));
        verify(employeeRepository, never()).findByIdAndWorkspaceId(org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyString());
        verify(attendanceRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void acceptsEqualCheckInAndCheckOutTimes() {
        var request = new AttendanceRequest(7L, LocalDate.of(2026, 12, 5),
                AttendanceStatus.PRESENT, java.time.LocalTime.of(9, 0), java.time.LocalTime.of(9, 0));
        when(employeeRepository.findByIdAndWorkspaceId(7L, "legacy")).thenReturn(java.util.Optional.of(new org.example.model.Employee()));
        when(attendanceRepository.existsByEmployeeIdAndAttendanceDateAndWorkspaceId(7L, request.attendanceDate(), "legacy")).thenReturn(false);
        when(attendanceRepository.save(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> invocation.getArgument(0));
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> service.createAttendance(request));
    }
}
