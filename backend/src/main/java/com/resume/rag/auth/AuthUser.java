package com.resume.rag.auth;

import java.time.Instant;

public record AuthUser(
        String id,
        String username,
        String role,
        String roleName,
        boolean enabled,
        Instant createdAt
) {
    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role);
    }
}
