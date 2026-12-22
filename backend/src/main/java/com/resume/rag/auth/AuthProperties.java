package com.resume.rag.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.auth")
public class AuthProperties {

    private String secret = "rag-knowledge-local-dev-secret-2026";
    private long tokenTtlHours = 24;
    private String defaultAdminPassword = "admin123";
    private String defaultUserPassword = "user123";

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public long getTokenTtlHours() {
        return tokenTtlHours;
    }

    public void setTokenTtlHours(long tokenTtlHours) {
        this.tokenTtlHours = tokenTtlHours;
    }

    public String getDefaultAdminPassword() {
        return defaultAdminPassword;
    }

    public void setDefaultAdminPassword(String defaultAdminPassword) {
        this.defaultAdminPassword = defaultAdminPassword;
    }

    public String getDefaultUserPassword() {
        return defaultUserPassword;
    }

    public void setDefaultUserPassword(String defaultUserPassword) {
        this.defaultUserPassword = defaultUserPassword;
    }

    public String effectiveSecret() {
        return (secret == null || secret.isBlank()) ? "rag-knowledge-local-dev-secret-2026" : secret.trim();
    }

    public long effectiveTokenTtlSeconds() {
        return Math.max(1, tokenTtlHours) * 3600L;
    }

    public String effectiveAdminPassword() {
        return (defaultAdminPassword == null || defaultAdminPassword.isBlank()) ? "admin123" : defaultAdminPassword;
    }

    public String effectiveUserPassword() {
        return (defaultUserPassword == null || defaultUserPassword.isBlank()) ? "user123" : defaultUserPassword;
    }
}
