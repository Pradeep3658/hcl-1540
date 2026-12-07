package com.campus.security;

import com.campus.entity.Payroll;
import com.campus.repository.PayrollRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PayrollOwnershipTest {
    private final PayrollRepository payroll = mock(PayrollRepository.class);
    private final PayrollOwnership ownership = new PayrollOwnership(payroll);

    @Test
    void employeeCanReadOnlyTheirOwnPayrollRows() {
        when(payroll.findByIdAndWorkspaceId(100L, "legacy")).thenReturn(Optional.of(payrollFor(21L)));
        var employee = authenticationFor(21);
        assertTrue(ownership.ownsEmployee(employee, 21L));
        assertTrue(ownership.ownsPayroll(employee, 100L));
        assertFalse(ownership.ownsEmployee(employee, 22L));
        assertFalse(ownership.ownsPayroll(employee, 101L));
        assertFalse(ownership.ownsPayroll(authenticationFor(22), 100L));
    }

    private static Payroll payrollFor(Long employeeId) {
        Payroll record = new Payroll();
        record.setEmployeeId(employeeId);
        return record;
    }

    private static JwtAuthenticationToken authenticationFor(long employeeId) {
        Jwt jwt = Jwt.withTokenValue("test-token").header("alg", "RS256")
                .claim("employee_id", employeeId).build();
        return new JwtAuthenticationToken(jwt);
    }
}
