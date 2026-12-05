package org.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

@SpringBootApplication
@EnableMethodSecurity
public class HrmsAttendanceServiceApplication {

    public static void main(String[] args) {

        SpringApplication.run(
                HrmsAttendanceServiceApplication.class, args
        );

        System.out.println(
                "HRMS Attendance Service Started Successfully!"
        );
    }
}
