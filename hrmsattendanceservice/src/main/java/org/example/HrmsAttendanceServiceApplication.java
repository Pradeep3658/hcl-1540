package org.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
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