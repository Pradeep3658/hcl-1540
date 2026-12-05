package com.campus.security;

import com.campus.controller.PayrollController;
import com.campus.dto.PayrollDTO;
import com.campus.service.PayrollService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(value = PayrollController.class, properties = "JWT_ISSUER_URI=http://issuer.example.test")
@Import(PayrollControllerSecurityTest.SecurityTestConfig.class)
class PayrollControllerSecurityTest {
    @Autowired MockMvc mvc;
    @MockitoBean PayrollService payrollService;
    @MockitoBean(name = "payrollOwnership") PayrollOwnership ownership;

    @Test
    void missingTokenIsUnauthorizedAndEmployeeCannotListPayroll() throws Exception {
        mvc.perform(get("/api/payroll")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/payroll").with(jwt().authorities(() -> "ROLE_EMPLOYEE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void employeeCanReadOnlyTheirOwnPayroll() throws Exception {
        PayrollDTO payroll = new PayrollDTO(); payroll.setEmployeeId(21L);
        when(ownership.ownsEmployee(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(21L))).thenReturn(true);
        when(ownership.ownsEmployee(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(22L))).thenReturn(false);
        when(payrollService.getPayrollByEmployeeId(21L)).thenReturn(List.of(payroll));
        when(payrollService.getPayrollByEmployeeId(22L)).thenReturn(List.of(payroll));
        mvc.perform(get("/api/payroll/employee/21").with(jwt().jwt(token -> token.claim("employee_id", 21L))
                        .authorities(() -> "ROLE_EMPLOYEE")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/payroll/employee/22").with(jwt().jwt(token -> token.claim("employee_id", 21L))
                        .authorities(() -> "ROLE_EMPLOYEE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void hrCanListPayroll() throws Exception {
        when(payrollService.getAllPayrolls()).thenReturn(List.of());
        mvc.perform(get("/api/payroll").with(jwt().authorities(() -> "ROLE_HR")))
                .andExpect(status().isOk());
    }

    @TestConfiguration
    @EnableMethodSecurity
    @EnableWebSecurity
    static class SecurityTestConfig {
        @Bean
        SecurityFilterChain testSecurity(HttpSecurity http) throws Exception {
            return http.csrf(csrf -> csrf.disable())
                    .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .oauth2ResourceServer(resource -> resource.jwt(jwt -> jwt.decoder(token -> null)))
                    .build();
        }
    }
}
