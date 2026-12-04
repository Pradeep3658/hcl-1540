package com.campus.dto;

import java.time.LocalDate;
import java.time.LocalTime;

public record AttendanceDTO(
        Long id,
        Long employeeId,
        LocalDate attendanceDate,
        String status,
        LocalTime checkInTime,
        LocalTime checkOutTime
) {
}