package com.campus.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;

@Entity
@Table(name = "payroll")
@Getter
@Setter
@NoArgsConstructor
public class Payroll {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", length = 36, nullable = false, updatable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private String workspaceId = "legacy";

    public void assignWorkspace(String workspaceId) {
        this.workspaceId = workspaceId;
    }


    private Long employeeId;

    private BigDecimal basicSalary;

    private BigDecimal bonus;

    private BigDecimal deductions;

    private BigDecimal netSalary;

    private Integer month;

    private Integer year;
}