package com.peopledesk.auth.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.io.Console;
import java.util.Arrays;

/** Offline helper for producing environment-stored BCrypt hashes; it is not an HTTP endpoint. */
public final class BcryptHashCli {
    private BcryptHashCli() { }

    public static void main(String[] args) {
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("Run this helper in an interactive terminal so the value is not echoed");
        }
        char[] secret = console.readPassword("Enter value to hash (input hidden): ");
        if (secret == null || secret.length < 14 || new String(secret).getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            if (secret != null) Arrays.fill(secret, '\0');
            throw new IllegalArgumentException("Use 14 to 72 UTF-8 bytes");
        }
        try {
            System.out.println(new BCryptPasswordEncoder(12).encode(new String(secret)));
        } finally {
            Arrays.fill(secret, '\0');
        }
    }
}
