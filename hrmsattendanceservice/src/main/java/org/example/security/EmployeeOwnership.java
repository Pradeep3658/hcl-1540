package org.example.security;

import org.example.model.Attendance;
import org.example.repository.AttendanceRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component("employeeOwnership")
public class EmployeeOwnership {
    private final AttendanceRepository attendanceRepository;

    public EmployeeOwnership(AttendanceRepository attendanceRepository) {
        this.attendanceRepository = attendanceRepository;
    }

    public boolean ownsEmployee(Authentication authentication, Long employeeId) {
        if (authentication == null || employeeId == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            return false;
        }
        Object claim = jwt.getClaims().get("employee_id");
        return claim instanceof Number number && number.longValue() == employeeId;
    }

    public boolean ownsAttendance(Authentication authentication, Long attendanceId) {
        if (attendanceId == null) return false;
        return attendanceRepository.findByIdAndWorkspaceId(attendanceId, Workspace.from(authentication))
                .map(Attendance::getEmployee)
                .map(employee -> ownsEmployee(authentication, employee.getId()))
                .orElse(false);
    }
}
