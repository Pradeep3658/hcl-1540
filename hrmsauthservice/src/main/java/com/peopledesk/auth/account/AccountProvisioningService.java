package com.peopledesk.auth.account;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

@Service
public class AccountProvisioningService {
    private final UserAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;

    public AccountProvisioningService(UserAccountRepository accounts, PasswordEncoder passwordEncoder) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserAccount provision(String email, String initialPassword, AccountRole role, Long employeeId) {
        String normalizedEmail = UserAccount.normalizeEmail(email);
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
        if (employeeId != null && accounts.existsByEmployeeId(employeeId)) {
            throw new IllegalArgumentException("This employee ID is already linked to an account");
        }
        return accounts.save(new UserAccount(normalizedEmail, passwordEncoder.encode(initialPassword), employeeId, role));
    }

    @Transactional
    public UserAccount changeRole(Long accountId, AccountRole role, Long employeeId) {
        if (role == null || (role == AccountRole.EMPLOYEE) != (employeeId != null)) {
            throw new IllegalArgumentException("Only EMPLOYEE accounts may have an employee ID mapping");
        }
        UserAccount account = accounts.findById(accountId)
                .orElseThrow(() -> new IllegalArgumentException("Account not found"));
        if (employeeId != null && !employeeId.equals(account.getEmployeeId()) && accounts.existsByEmployeeId(employeeId)) {
            throw new IllegalArgumentException("This employee ID is already linked to an account");
        }
        account.changeRole(role, employeeId);
        return accounts.save(account);
    }
}
