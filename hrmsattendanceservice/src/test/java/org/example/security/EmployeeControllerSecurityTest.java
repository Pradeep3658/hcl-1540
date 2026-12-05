package org.example.security;

import org.example.controller.EmployeeController;
import org.example.model.Employee;
import org.example.service.EmployeeService;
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

@WebMvcTest(value = EmployeeController.class, properties = "JWT_ISSUER_URI=http://issuer.example.test")
@Import(EmployeeControllerSecurityTest.SecurityTestConfig.class)
class EmployeeControllerSecurityTest {
    @Autowired MockMvc mvc;
    @MockitoBean EmployeeService employeeService;
    @MockitoBean(name = "employeeOwnership") EmployeeOwnership ownership;

    @Test
    void missingTokenIsUnauthorized() throws Exception {
        mvc.perform(get("/employees")).andExpect(status().isUnauthorized());
    }

    @Test
    void employeeCannotReadDirectoryButHrCan() throws Exception {
        when(employeeService.getAllEmployees()).thenReturn(List.of());
        mvc.perform(get("/employees").with(jwt().authorities(() -> "ROLE_EMPLOYEE")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/employees").with(jwt().authorities(() -> "ROLE_HR")))
                .andExpect(status().isOk());
    }

    @Test
    void employeeOwnershipControlsIndividualProfileReads() throws Exception {
        Employee employee = new Employee(); employee.setId(21L);
        when(ownership.ownsEmployee(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(21L))).thenReturn(true);
        when(ownership.ownsEmployee(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(22L))).thenReturn(false);
        when(employeeService.getEmployeeById(21L)).thenReturn(employee);
        when(employeeService.getEmployeeById(22L)).thenReturn(employee);
        mvc.perform(get("/findbyid/21").with(jwt().jwt(token -> token.claim("employee_id", 21L))
                        .authorities(() -> "ROLE_EMPLOYEE")))
                .andExpect(status().isOk());
        mvc.perform(get("/findbyid/22").with(jwt().jwt(token -> token.claim("employee_id", 21L))
                        .authorities(() -> "ROLE_EMPLOYEE")))
                .andExpect(status().isForbidden());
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
