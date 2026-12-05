package com.peopledesk.auth.security;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.util.HexFormat;

@Service
public class LoginRateLimitStore {
    private static final int MAX_FAILURES = 5;
    private static final long WINDOW_MS = Duration.ofMinutes(15).toMillis();
    private final JdbcTemplate jdbc;
    private final byte[] hmacKey;

    public LoginRateLimitStore(JdbcTemplate jdbc, @Value("${AUTH_RATE_LIMIT_HMAC_KEY}") String hmacKey) {
        this.jdbc = jdbc;
        if (hmacKey.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("AUTH_RATE_LIMIT_HMAC_KEY must contain at least 32 bytes");
        }
        this.hmacKey = hmacKey.getBytes(StandardCharsets.UTF_8);
    }

    public boolean isBlocked(String email) {
        String key = key(email);
        Long blockedUntil = jdbc.query("SELECT blocked_until_ms FROM login_rate_limit WHERE bucket_key = ?",
                rs -> rs.next() ? (Long) rs.getObject(1) : null, key);
        return blockedUntil != null && blockedUntil > System.currentTimeMillis();
    }

    @Transactional
    public void recordFailure(String email) {
        String key = key(email);
        long now = System.currentTimeMillis();
        jdbc.update("INSERT IGNORE INTO login_rate_limit (bucket_key, window_started_ms, failed_attempts, blocked_until_ms) VALUES (?, ?, 0, NULL)", key, now);
        RateRow row = jdbc.queryForObject("SELECT failed_attempts, window_started_ms, blocked_until_ms FROM login_rate_limit WHERE bucket_key = ? FOR UPDATE",
                (rs, rowNum) -> new RateRow(rs.getInt(1), rs.getLong(2), (Long) rs.getObject(3)), key);
        if (row == null || (row.blockedUntil() != null && row.blockedUntil() > now)) return;
        boolean newWindow = now - row.windowStarted() >= WINDOW_MS;
        int failures = newWindow ? 1 : row.failures() + 1;
        Long blockedUntil = failures >= MAX_FAILURES ? now + WINDOW_MS : null;
        jdbc.update("UPDATE login_rate_limit SET failed_attempts = ?, window_started_ms = ?, blocked_until_ms = ? WHERE bucket_key = ?",
                failures, newWindow ? now : row.windowStarted(), blockedUntil, key);
    }

    @Transactional
    public void clear(String email) {
        jdbc.update("DELETE FROM login_rate_limit WHERE bucket_key = ?", key(email));
    }

    private String key(String email) {
        try {
            String normalized = email == null ? "unknown" : email.trim().toLowerCase(java.util.Locale.ROOT);
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacKey, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(normalized.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Could not create login rate-limit key");
        }
    }

    private record RateRow(int failures, long windowStarted, Long blockedUntil) { }
}
