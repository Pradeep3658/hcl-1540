package com.campus.repository;

import com.campus.entity.Payroll;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PayrollRepository extends JpaRepository<Payroll, Long> {

    java.util.Optional<Payroll> findByIdAndWorkspaceId(Long id, String workspaceId);
    List<Payroll> findAllByWorkspaceId(String workspaceId);
    long countByWorkspaceId(String workspaceId);
    List<Payroll> findByEmployeeIdAndWorkspaceId(Long employeeId, String workspaceId);

    List<Payroll> findByMonthAndYearAndWorkspaceId(Integer month, Integer year, String workspaceId);

}