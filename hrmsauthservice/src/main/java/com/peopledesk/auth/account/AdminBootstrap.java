package com.peopledesk.auth.account;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.regex.Pattern;

@Configuration
public class AdminBootstrap {
    private static final Pattern BCRYPT = Pattern.compile("^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$");

    @Bean
    ApplicationRunner bootstrapAdmin(
            UserAccountRepository accounts,
            @Value("${BOOTSTRAP_ADMIN_EMAIL:}") String email,
            @Value("${BOOTSTRAP_ADMIN_PASSWORD_HASH:}") String encodedPassword
    ) {
        return args -> {
            if (email.isBlank() && encodedPassword.isBlank()) return;
            if (email.isBlank() || !BCRYPT.matcher(encodedPassword).matches()) {
                throw new IllegalStateException("Provide both BOOTSTRAP_ADMIN_EMAIL and a BCrypt BOOTSTRAP_ADMIN_PASSWORD_HASH");
            }
            String normalizedEmail = UserAccount.normalizeEmail(email);
            if (!accounts.existsByEmail(normalizedEmail)) {
                accounts.save(new UserAccount(normalizedEmail, encodedPassword, null, AccountRole.ADMIN));
            }
        };
    }
}
