package com.peopledesk.auth.account;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AccountProvisioningServiceTest {
    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final AccountProvisioningService service = new AccountProvisioningService(accounts, encoder);

    @Test
    void provisionsNormalizedAdminAccountWithOnlyBcryptHashPersisted() {
        when(accounts.existsByEmail("admin@example.test")).thenReturn(false);
        when(accounts.save(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));
        UserAccount created = service.provision(" ADMIN@EXAMPLE.TEST ", "a-long-initial-password", AccountRole.ADMIN, null);
        assertEquals("admin@example.test", created.getEmail());
        assertTrue(encoder.matches("a-long-initial-password", created.getPasswordHash()));
        assertFalse(created.getPasswordHash().equals("a-long-initial-password"));
        assertEquals(AccountRole.ADMIN, created.getRoles().iterator().next());
    }

    @Test
    void requiresEmployeeMappingOnlyForEmployeeRole() {
        when(accounts.existsByEmail("employee@example.test")).thenReturn(false);
        when(accounts.existsByEmployeeIdAndWorkspaceId(41L, "legacy")).thenReturn(false);
        when(accounts.save(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));
        assertEquals(41L, service.provision("employee@example.test", "a-long-initial-password",
                AccountRole.EMPLOYEE, 41L).getEmployeeId());
        assertThrows(IllegalArgumentException.class, () -> service.provision("hr@example.test",
                "a-long-initial-password", AccountRole.EMPLOYEE, null));
        assertThrows(IllegalArgumentException.class, () -> service.provision("another@example.test",
                "a-long-initial-password", AccountRole.HR, 42L));
    }

    @Test
    void rejectsShortPasswordsAndDuplicateEmail() {
        assertThrows(IllegalArgumentException.class,
                () -> service.provision("hr@example.test", "short", AccountRole.HR, null));
        when(accounts.existsByEmail("hr@example.test")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.provision("hr@example.test",
                "a-long-initial-password", AccountRole.HR, null));
    }
}
