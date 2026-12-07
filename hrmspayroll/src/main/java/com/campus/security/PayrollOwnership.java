package com.campus.security;

import com.campus.repository.PayrollRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component("payrollOwnership")
public class PayrollOwnership {
    private final PayrollRepository payrollRepository;

    public PayrollOwnership(PayrollRepository payrollRepository) {
        this.payrollRepository = payrollRepository;
    }

    public boolean ownsEmployee(Authentication authentication, Long employeeId) {
        if (authentication == null || employeeId == null || !(authentication.getPrincipal() instanceof Jwt jwt)) return false;
        Object claim = jwt.getClaims().get("employee_id");
        return claim instanceof Number number && number.longValue() == employeeId;
    }

    public boolean ownsPayroll(Authentication authentication, Long payrollId) {
        if (payrollId == null) return false;
        return payrollRepository.findByIdAndWorkspaceId(payrollId, Workspace.from(authentication))
                .map(payroll -> ownsEmployee(authentication, payroll.getEmployeeId()))
                .orElse(false);
    }
}
