package org.example.controller;

import org.example.model.Employee;
import org.example.service.EmployeeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;

@RestController
public class EmployeeController {

    @Autowired
    private EmployeeService employeeService;

    // Welcome Page
    @GetMapping("/")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public String hello() {
        return "Welcome to Employee Management System";
    }

    @GetMapping("/employees")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public List<Employee> getAllEmployees() {
        return employeeService.getAllEmployees();
    }

    @GetMapping("/employees/me")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public Employee getMyEmployee(@AuthenticationPrincipal Jwt jwt) {
        Object employeeId = jwt.getClaims().get("employee_id");
        if (!(employeeId instanceof Number number)) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN, "Employee account is not linked");
        }
        return employeeService.getEmployeeById(number.longValue());
    }

    @PostMapping("/addEmp")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public ResponseEntity<?> createEmployee(@RequestBody Employee employee) {
        if (employee.getName() == null || employee.getName().isBlank()
                || employee.getEmail() == null || employee.getEmail().isBlank()
                || employee.getDesignation() == null || employee.getDesignation().isBlank()
                || employee.getTechStack() == null || employee.getTechStack().isBlank()) {
            return ResponseEntity.badRequest().body("name, email, designation, and techStack are required");
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(employeeService.saveEmployee(employee));
    }

    // 2. Find Employee By ID
    @GetMapping("/findbyid/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR') or @employeeOwnership.ownsEmployee(authentication,#id)")
    public Employee getEmpById(@PathVariable long id) {
        return employeeService.getEmployeeById(id);
    }

    // 3. Delete Employee By ID
    @DeleteMapping("/deleteEmp/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public String deleteEmployee(@PathVariable long id) {
        return employeeService.deleteEmployeeById(id);
    }

    // 4. Update Employee By ID
    @PutMapping("/updateEmp/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public Employee updateEmployee(
            @PathVariable long id,
            @RequestBody Employee employee) {

        return employeeService.updateEmployeeById(id, employee);
    }
}
