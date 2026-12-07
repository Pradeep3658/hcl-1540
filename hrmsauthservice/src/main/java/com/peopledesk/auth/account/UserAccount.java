package com.peopledesk.auth.account;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "app_user")
public class UserAccount {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 190)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "employee_id")
    private Long employeeId;

    @Column(name = "workspace_id", nullable = false, length = 36, updatable = false)
    private String workspaceId = "legacy";

    @Column(name = "full_name", length = 120)
    private String fullName;

    public void assignWorkspace(String workspaceId, String fullName) {
        this.workspaceId = workspaceId;
        this.fullName = fullName;
    }

    public String getWorkspaceId() { return workspaceId; }
    public String getFullName() { return fullName; }

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "app_user_role", joinColumns = @JoinColumn(name = "user_id"),
            uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "role"}))
    @Column(name = "role", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private Set<AccountRole> roles = new HashSet<>();

    protected UserAccount() {
    }

    public UserAccount(String email, String passwordHash, Long employeeId, AccountRole role) {
        this.email = normalizeEmail(email);
        this.passwordHash = passwordHash;
        this.employeeId = employeeId;
        this.roles.add(role);
        this.createdAt = Instant.now();
        validateRoleLink();
    }

    public static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    public void validateRoleLink() {
        if (roles.contains(AccountRole.EMPLOYEE) != (employeeId != null)) {
            throw new IllegalArgumentException("EMPLOYEE accounts require exactly one employee ID mapping");
        }
    }

    public void disable() { this.enabled = false; }
    public void enable() { this.enabled = true; }
    public void changeRole(AccountRole role, Long employeeId) {
        this.roles.clear();
        this.roles.add(role);
        this.employeeId = employeeId;
        validateRoleLink();
    }
    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Long getEmployeeId() { return employeeId; }
    public boolean isEnabled() { return enabled; }
    public Instant getCreatedAt() { return createdAt; }
    public Set<AccountRole> getRoles() { return Set.copyOf(roles); }
}
