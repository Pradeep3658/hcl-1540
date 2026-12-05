package com.campus.client;

import com.campus.dto.AttendanceDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;
import java.util.Map;

@FeignClient(name = "hrmsattendanceservice", configuration = com.campus.config.AttendanceClientOAuth2Configuration.class)
public interface AttendanceClient {

    @GetMapping("/actuator/health")
    Map<String, Object> checkHealth();

    @GetMapping("/attendance/employee/{employeeId}")
    List<AttendanceDTO> getAttendanceByEmployee(
            @PathVariable("employeeId") Long employeeId
    );
}
