package org.example.service;

import org.example.repository.AttendanceRepository;
import org.example.repository.EmployeeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmployeeServiceTest {

    private final EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
    private final AttendanceRepository attendanceRepository = mock(AttendanceRepository.class);
    private final EmployeeService service = new EmployeeService(employeeRepository, attendanceRepository);

    @Test
    void preventsDeletingEmployeesWithAttendanceHistory() {
        when(employeeRepository.existsByIdAndWorkspaceId(9L, "legacy")).thenReturn(true);
        when(attendanceRepository.existsByEmployeeIdAndWorkspaceId(9L, "legacy")).thenReturn(true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.deleteEmployeeById(9L));

        assertEquals(409, error.getStatusCode().value());
        verify(employeeRepository, never()).deleteById(9L);
    }

    @Test
    void deletesEmployeeWithoutAttendance() {
        when(employeeRepository.existsByIdAndWorkspaceId(9L, "legacy")).thenReturn(true);
        when(attendanceRepository.existsByEmployeeIdAndWorkspaceId(9L, "legacy")).thenReturn(false);

        assertEquals("Employee deleted successfully", service.deleteEmployeeById(9L));
        verify(employeeRepository).deleteById(9L);
    }
}
