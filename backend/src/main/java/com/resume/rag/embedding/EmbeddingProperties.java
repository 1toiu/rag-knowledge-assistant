package com.resume.rag.embedding;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.embedding")
public record EmbeddingProperties(
        String baseUrl,
        Duration timeout
) {
    private static final String DEFAULT_BASE_URL = "http://127.0.0.1:8001";
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);

    public String effectiveBaseUrl() {
        if (baseUrl != null && !baseUrl.isBlank()) {
            return baseUrl.trim();
        }
        return DEFAULT_BASE_URL;
    }

    public Duration effectiveTimeout() {
        if (timeout != null) {
            return timeout;
        }
        return DEFAULT_TIMEOUT;
    }
}
