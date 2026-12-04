package org.example.dto;

import org.example.model.AttendanceStatus;

import java.time.LocalDate;
import java.time.LocalTime;

public record AttendanceResponse(
        Long id,
        Long employeeId,
        LocalDate attendanceDate,
        AttendanceStatus status,
        LocalTime checkInTime,
        LocalTime checkOutTime
) {
}
