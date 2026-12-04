package org.example.service;

import org.example.model.Employee;
import org.example.repository.EmployeeRepository;
import org.example.repository.AttendanceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final AttendanceRepository attendanceRepository;

    public EmployeeService(EmployeeRepository employeeRepository, AttendanceRepository attendanceRepository) {
        this.employeeRepository = employeeRepository;
        this.attendanceRepository = attendanceRepository;
    }

    public Employee saveEmployee(Employee employee) {
        return employeeRepository.save(employee);
    }

    // 2. Find Employee By ID
    public Employee getEmployeeById(long id) {
        return employeeRepository.findById(id).orElse(null);
    }

    // 3. Get All Employees
    public List<Employee> getAllEmployees() {
        return employeeRepository.findAll();
    }

    // 4. Delete Employee By ID
    public String deleteEmployeeById(long id) {

        if (!employeeRepository.existsById(id)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Employee not found with ID: " + id);
        }

        if (attendanceRepository.existsByEmployeeId(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Employee cannot be deleted while attendance records exist");
        }

        employeeRepository.deleteById(id);
        return "Employee deleted successfully";
    }

    // 5. Update Employee By ID
    public Employee updateEmployeeById(long id, Employee newEmployee) {

        Employee employee = employeeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Employee not found with ID: " + id));

        employee.setName(newEmployee.getName());
        employee.setEmail(newEmployee.getEmail());
        employee.setDepartment(newEmployee.getDepartment());
        employee.setDesignation(newEmployee.getDesignation());
        employee.setTechStack(newEmployee.getTechStack());
        employee.setSalary(newEmployee.getSalary());

        return employeeRepository.save(employee);
    }
}
