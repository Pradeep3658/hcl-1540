package com.peopledesk.auth.account;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Service
public class SignupService {
    private final JdbcTemplate jdbc;
    private final UserAccountRepository accounts;
    private final PasswordEncoder passwords;

    public SignupService(JdbcTemplate jdbc, UserAccountRepository accounts, PasswordEncoder passwords) {
        this.jdbc = jdbc;
        this.accounts = accounts;
        this.passwords = passwords;
    }

    @Transactional
    public void register(String fullName, String email, String password, String confirmation) {
        if (fullName.isBlank() || fullName.chars().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter your full name");
        }
        if (!password.equals(confirmation) || password.codePointCount(0, password.length()) < 14
                || password.isBlank() || password.getBytes(StandardCharsets.UTF_8).length > 72
                || password.indexOf(0) >= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use matching passwords with at least 14 characters and at most 72 UTF-8 bytes");
        }
        String normalized = UserAccount.normalizeEmail(email);
        if (accounts.existsByEmail(normalized)) throw duplicate();
        if (jdbc.update("UPDATE signup_capacity SET registrations = registrations + 1 WHERE id = 1 AND registrations < 100") != 1) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Demo registration capacity has been reached");
        }
        UserAccount account = new UserAccount(normalized, passwords.encode(password), null, AccountRole.ADMIN);
        String workspace = UUID.randomUUID().toString();
        account.assignWorkspace(workspace, fullName.strip());
        try {
            accounts.saveAndFlush(account);
        } catch (DataIntegrityViolationException ex) {
            throw duplicate();
        }
        jdbc.update("""
                INSERT INTO hrms_attendance_db.employees
                    (workspace_id, name, email, department, designation, tech_stack, salary)
                VALUES (?, 'Alex Sample', 'alex@example.invalid', 'Demo', 'Sample employee', 'Java', 1000)
                """, workspace);
    }

    private static ResponseStatusException duplicate() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "An account already exists for this email");
    }
}
