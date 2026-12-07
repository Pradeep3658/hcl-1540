package com.peopledesk.auth.account;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

@Service
public class AccountProvisioningService {
    private final UserAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;

    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;

    public AccountProvisioningService(UserAccountRepository accounts, PasswordEncoder passwordEncoder) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserAccount provision(String email, String initialPassword, AccountRole role, Long employeeId) {
        return provision(email, initialPassword, role, employeeId, "legacy");
    }

    @Transactional
    public UserAccount provision(String email, String initialPassword, AccountRole role, Long employeeId, String workspace) {
        if (!"legacy".equals(workspace) && accounts.countByWorkspaceId(workspace) >= 12) {
            throw new IllegalArgumentException("Demo account limit reached");
        }
        validateEmployeeWorkspace(employeeId, workspace);
        String normalizedEmail = UserAccount.normalizeEmail(email);
        if (!"legacy".equals(workspace) && !normalizedEmail.endsWith(".invalid")) {
            throw new IllegalArgumentException("Demo accounts must use a fictional email domain ending in .invalid");
        }
        if (initialPassword == null || initialPassword.length() < 14
                || initialPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Initial password must contain 14 to 72 UTF-8 bytes");
        }
        if (role == null || (role == AccountRole.EMPLOYEE) != (employeeId != null)) {
            throw new IllegalArgumentException("Only EMPLOYEE accounts may have an employee ID mapping");
        }
        if (accounts.existsByEmail(normalizedEmail)) {
            throw new IllegalArgumentException("An account already exists for this email");
        }
        if (employeeId != null && accounts.existsByEmployeeIdAndWorkspaceId(employeeId, workspace)) {
            throw new IllegalArgumentException("This employee ID is already linked to an account");
        }
        UserAccount account = new UserAccount(normalizedEmail, passwordEncoder.encode(initialPassword), employeeId, role);
        account.assignWorkspace(workspace, null);
        return accounts.save(account);
    }

    @Transactional
    public UserAccount changeRole(Long accountId, AccountRole role, Long employeeId) {
        return changeRole(accountId, role, employeeId, "legacy");
    }

    @Transactional
    public UserAccount changeRole(Long accountId, AccountRole role, Long employeeId, String workspace) {
        validateEmployeeWorkspace(employeeId, workspace);
        if (role == null || (role == AccountRole.EMPLOYEE) != (employeeId != null)) {
            throw new IllegalArgumentException("Only EMPLOYEE accounts may have an employee ID mapping");
        }
        UserAccount account = accounts.findByIdAndWorkspaceId(accountId, workspace)
                .orElseThrow(() -> new IllegalArgumentException("Account not found"));
        if (employeeId != null && !employeeId.equals(account.getEmployeeId()) && accounts.existsByEmployeeIdAndWorkspaceId(employeeId, workspace)) {
            throw new IllegalArgumentException("This employee ID is already linked to an account");
        }
        account.changeRole(role, employeeId);
        return accounts.save(account);
    }

    private void validateEmployeeWorkspace(Long employeeId, String workspace) {
        if (employeeId == null || "legacy".equals(workspace)) return;
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM hrms_attendance_db.employees WHERE id = ? AND workspace_id = ?",
                Integer.class, employeeId, workspace);
        if (count == null || count != 1) throw new IllegalArgumentException("Employee does not belong to this workspace");
    }
}
