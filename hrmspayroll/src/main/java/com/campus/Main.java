package com.campus;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableMethodSecurity
@EnableFeignClients
public class Main {

    public static void main(String[] args) {

        SpringApplication.run(Main.class, args);

        System.out.println("HRMS Payroll Service Started Successfully!");
    }
}
