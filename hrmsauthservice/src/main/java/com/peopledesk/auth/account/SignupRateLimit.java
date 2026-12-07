package com.peopledesk.auth.account;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HexFormat;

@Service
public class SignupRateLimit {
    private static final long WINDOW = Duration.ofMinutes(15).toMillis();
    private final JdbcTemplate jdbc;
    private final byte[] key;

    public SignupRateLimit(JdbcTemplate jdbc, @Value("${AUTH_RATE_LIMIT_HMAC_KEY}") String key) {
        this.jdbc = jdbc;
        this.key = key.getBytes(StandardCharsets.UTF_8);
    }

    @Transactional
    public boolean reserve(String address) {
        long now = System.currentTimeMillis();
        long window = now / WINDOW * WINDOW;
        Integer attempts = jdbc.queryForObject(
                "SELECT IF(window_start = ?, attempts, 0) FROM signup_capacity WHERE id = 1 FOR UPDATE",
                Integer.class, window);
        if (attempts == null || attempts >= 40) return false;
        jdbc.update("DELETE FROM signup_ip_limit WHERE window_start < ?", window);
        String bucket = digest(address);
        jdbc.update("INSERT IGNORE INTO signup_ip_limit (bucket_key, window_start, attempts) VALUES (?, ?, 0)", bucket, window);
        if (jdbc.update("UPDATE signup_ip_limit SET attempts = attempts + 1 WHERE bucket_key = ? AND attempts < 8", bucket) != 1) {
            return false;
        }
        jdbc.update("UPDATE signup_capacity SET attempts = ?, window_start = ? WHERE id = 1", attempts + 1, window);
        return true;
    }

    private String digest(String address) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(("signup:" + address).getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException ex) {
            throw new IllegalStateException("Unable to reserve a signup attempt", ex);
        }
    }
}
