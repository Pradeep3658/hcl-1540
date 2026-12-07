package org.example.repository;

import org.example.model.Attendance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    java.util.Optional<Attendance> findByIdAndWorkspaceId(Long id, String workspaceId);
    List<Attendance> findAllByWorkspaceId(String workspaceId);
    boolean existsByEmployeeIdAndWorkspaceId(Long employeeId, String workspaceId);
    long countByWorkspaceId(String workspaceId);

    List<Attendance> findByEmployeeIdAndWorkspaceIdOrderByAttendanceDateDesc(Long employeeId, String workspaceId);

    List<Attendance> findByAttendanceDateAndWorkspaceIdOrderByEmployeeId(LocalDate attendanceDate, String workspaceId);

    boolean existsByEmployeeIdAndAttendanceDateAndWorkspaceId(Long employeeId, LocalDate attendanceDate, String workspaceId);

    boolean existsByEmployeeIdAndAttendanceDateAndIdNotAndWorkspaceId(
            Long employeeId,
            LocalDate attendanceDate,
            Long id, String workspaceId
    );
}
