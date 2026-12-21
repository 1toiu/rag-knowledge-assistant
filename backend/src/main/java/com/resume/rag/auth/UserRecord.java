package com.resume.rag.auth;

import java.time.Instant;

public record UserRecord(
        String id,
        String username,
        String passwordHash,
        String role,
        String roleName,
        boolean enabled,
        Instant createdAt
) {
    public AuthUser toAuthUser() {
        return new AuthUser(id, username, role, roleName, enabled, createdAt);
    }
}
