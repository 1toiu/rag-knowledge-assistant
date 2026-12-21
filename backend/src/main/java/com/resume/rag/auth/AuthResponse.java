package com.resume.rag.auth;

public record AuthResponse(
        String token,
        AuthUser user
) {
}
