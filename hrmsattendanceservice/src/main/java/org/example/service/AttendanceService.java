package org.example.service;

import org.example.security.Workspace;

import org.example.dto.AttendanceRequest;
import org.example.dto.AttendanceResponse;
import org.example.model.Attendance;
import org.example.model.AttendanceStatus;
import org.example.model.Employee;
import org.example.repository.AttendanceRepository;
import org.example.repository.EmployeeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
public class AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final EmployeeRepository employeeRepository;

    public AttendanceService(
            AttendanceRepository attendanceRepository,
            EmployeeRepository employeeRepository
    ) {
        this.attendanceRepository = attendanceRepository;
        this.employeeRepository = employeeRepository;
    }

    public AttendanceResponse createAttendance(AttendanceRequest request) {
        validateRequest(request);
        if (!Workspace.LEGACY.equals(Workspace.current()) && attendanceRepository.countByWorkspaceId(Workspace.current()) >= 500) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Demo attendance limit reached");
        }
        Employee employee = getEmployee(request.employeeId());

        if (attendanceRepository.existsByEmployeeIdAndAttendanceDateAndWorkspaceId(
                request.employeeId(), request.attendanceDate(), Workspace.current())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Attendance already exists for this employee and date"
            );
        }

        return toResponse(attendanceRepository.save(toAttendance(request, employee)));
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAllAttendance() {
        return attendanceRepository.findAllByWorkspaceId(Workspace.current()).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public AttendanceResponse getAttendanceById(Long id) {
        return toResponse(findAttendanceById(id));
    }

    private Attendance findAttendanceById(Long id) {
        return attendanceRepository.findByIdAndWorkspaceId(id, Workspace.current())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Attendance not found with ID: " + id));
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceByEmployee(Long employeeId) {
        if (!employeeRepository.existsByIdAndWorkspaceId(employeeId, Workspace.current())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Employee not found with ID: " + employeeId);
        }
        return attendanceRepository.findByEmployeeIdAndWorkspaceIdOrderByAttendanceDateDesc(employeeId, Workspace.current()).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceByDate(LocalDate date) {
        return attendanceRepository.findByAttendanceDateAndWorkspaceIdOrderByEmployeeId(date, Workspace.current()).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public AttendanceResponse updateAttendance(Long id, AttendanceRequest request) {
        validateRequest(request);
        Attendance attendance = findAttendanceById(id);
        Employee employee = getEmployee(request.employeeId());

        if (attendanceRepository.existsByEmployeeIdAndAttendanceDateAndIdNotAndWorkspaceId(
                request.employeeId(), request.attendanceDate(), id, Workspace.current())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Attendance already exists for this employee and date"
            );
        }

        attendance.setEmployee(employee);
        attendance.setAttendanceDate(request.attendanceDate());
        attendance.setStatus(request.status());
        attendance.setCheckInTime(request.checkInTime());
        attendance.setCheckOutTime(request.checkOutTime());
        return toResponse(attendanceRepository.save(attendance));
    }

    public void deleteAttendance(Long id) {
        Attendance attendance = findAttendanceById(id);
        attendanceRepository.delete(attendance);
    }

    private Employee getEmployee(Long employeeId) {
        if (employeeId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "employeeId is required");
        }
        return employeeRepository.findByIdAndWorkspaceId(employeeId, Workspace.current())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Employee not found with ID: " + employeeId));
    }

    private void validateRequest(AttendanceRequest request) {
        if (request == null
                || request.employeeId() == null
                || request.attendanceDate() == null
                || request.status() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "employeeId, attendanceDate, and status are required"
            );
        }

        if (request.status() != AttendanceStatus.PRESENT
                && (request.checkInTime() != null || request.checkOutTime() != null)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Check-in and check-out times are only valid for PRESENT attendance"
            );
        }

        if (request.checkOutTime() != null && request.checkInTime() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "checkInTime is required when checkOutTime is provided"
            );
        }

        LocalTime checkIn = request.checkInTime();
        LocalTime checkOut = request.checkOutTime();
        if (checkIn != null && checkOut != null && checkOut.isBefore(checkIn)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Check-out time must be at or after check-in for same-day attendance"
            );
        }
    }

    private Attendance toAttendance(AttendanceRequest request, Employee employee) {
        Attendance attendance = new Attendance();
        attendance.assignWorkspace(Workspace.current());
        attendance.setEmployee(employee);
        attendance.setAttendanceDate(request.attendanceDate());
        attendance.setStatus(request.status());
        attendance.setCheckInTime(request.checkInTime());
        attendance.setCheckOutTime(request.checkOutTime());
        return attendance;
    }

    private AttendanceResponse toResponse(Attendance attendance) {
        return new AttendanceResponse(
                attendance.getId(),
                attendance.getEmployee().getId(),
                attendance.getAttendanceDate(),
                attendance.getStatus(),
                attendance.getCheckInTime(),
                attendance.getCheckOutTime()
        );
    }
}
