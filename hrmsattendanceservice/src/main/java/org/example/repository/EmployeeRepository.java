package org.example.repository;

import org.example.model.Employee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    java.util.Optional<Employee> findByIdAndWorkspaceId(Long id, String workspaceId);
    java.util.List<Employee> findAllByWorkspaceId(String workspaceId);
    boolean existsByIdAndWorkspaceId(Long id, String workspaceId);
    long countByWorkspaceId(String workspaceId);

}