package org.example.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

public final class Workspace {
    public static final String LEGACY = "legacy";

    private Workspace() { }

    public static String current() {
        return from(SecurityContextHolder.getContext().getAuthentication());
    }

    public static String from(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) return LEGACY;
        Object claim = jwt.getClaims().get("workspace_id");
        if (claim == null) return LEGACY;
        if (claim instanceof String id && id.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")) return id;
        throw new AccessDeniedException("Invalid workspace claim");
    }

    public static String role(Jwt jwt, String role) {
        if (!jwt.hasClaim("workspace_id")) return role;
        return role.startsWith("DEMO_") ? role.substring(5) : "UNRECOGNIZED";
    }
}
