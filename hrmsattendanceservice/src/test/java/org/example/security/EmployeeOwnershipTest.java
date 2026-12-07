package org.example.security;

import org.example.model.Attendance;
import org.example.model.Employee;
import org.example.repository.AttendanceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EmployeeOwnershipTest {
    private final AttendanceRepository attendance = mock(AttendanceRepository.class);
    private final EmployeeOwnership ownership = new EmployeeOwnership(attendance);

    @Test
    void employeeCanAccessOnlyTheirLinkedEmployeeId() {
        var authentication = authenticationFor(21);
        assertTrue(ownership.ownsEmployee(authentication, 21L));
        assertFalse(ownership.ownsEmployee(authentication, 22L));
        assertFalse(ownership.ownsEmployee(authentication, null));
    }

    @Test
    void attendanceOwnershipIsResolvedFromPersistedEmployeeRelationship() {
        Employee recordOwner = new Employee();
        recordOwner.setId(21L);
        Attendance record = new Attendance();
        record.setEmployee(recordOwner);
        when(attendance.findByIdAndWorkspaceId(100L, "legacy")).thenReturn(Optional.of(record));
        assertTrue(ownership.ownsAttendance(authenticationFor(21), 100L));
        assertFalse(ownership.ownsAttendance(authenticationFor(22), 100L));
        assertFalse(ownership.ownsAttendance(authenticationFor(21), 101L));
    }

    private static JwtAuthenticationToken authenticationFor(long employeeId) {
        Jwt jwt = Jwt.withTokenValue("test-token").header("alg", "RS256")
                .claim("employee_id", employeeId).build();
        return new JwtAuthenticationToken(jwt);
    }
}
