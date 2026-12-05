package com.peopledesk.auth.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api")
public class AccountController {
    private final UserAccountRepository accounts;
    private final AccountProvisioningService provisioning;

    public AccountController(UserAccountRepository accounts, AccountProvisioningService provisioning) {
        this.accounts = accounts;
        this.provisioning = provisioning;
    }

    @GetMapping("/me")
    public CurrentUser currentUser(@AuthenticationPrincipal Jwt jwt) {
        return new CurrentUser(jwt.getSubject(), jwt.getClaimAsStringList("roles"), jwt.getClaim("employee_id"));
    }

    @GetMapping("/admin/accounts")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public List<AccountSummary> accounts() {
        return accounts.findAll().stream().map(AccountSummary::from).toList();
    }

    @PostMapping("/admin/accounts")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountSummary create(@Valid @RequestBody CreateAccountRequest request) {
        try {
            return AccountSummary.from(provisioning.provision(
                    request.email(), request.initialPassword(), request.role(), request.employeeId()));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    @PatchMapping("/admin/accounts/{id}/enabled")
    @PreAuthorize("hasRole('ADMIN')")
    public AccountSummary setEnabled(@PathVariable Long id, @Valid @RequestBody EnabledRequest request) {
        UserAccount account = accounts.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
        if (Boolean.TRUE.equals(request.enabled())) account.enable(); else account.disable();
        return AccountSummary.from(accounts.save(account));
    }

    @PatchMapping("/admin/accounts/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public AccountSummary setRole(@PathVariable Long id, @Valid @RequestBody RoleRequest request) {
        try {
            return AccountSummary.from(provisioning.changeRole(id, request.role(), request.employeeId()));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    @DeleteMapping("/admin/accounts/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        if (!accounts.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
        accounts.deleteById(id);
    }

    public record CreateAccountRequest(
            @NotNull @Email @Size(max = 190) String email,
            @NotNull @Size(min = 14, max = 72) String initialPassword,
            @NotNull AccountRole role,
            @Positive Long employeeId
    ) { }

    public record EnabledRequest(@NotNull Boolean enabled) { }
    public record RoleRequest(@NotNull AccountRole role, @Positive Long employeeId) { }
    public record CurrentUser(String email, List<String> roles, Object employeeId) { }
    public record AccountSummary(Long id, String email, AccountRole role, Long employeeId, boolean enabled) {
        static AccountSummary from(UserAccount account) {
            return new AccountSummary(account.getId(), account.getEmail(),
                    account.getRoles().iterator().next(), account.getEmployeeId(), account.isEnabled());
        }
    }
}
