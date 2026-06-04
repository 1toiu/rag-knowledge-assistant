package com.resume.rag.llm;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.llm")
public record LlmProperties(
        String apiKey,
        String baseUrl,
        String model,
        Duration timeout
) {
    private static final String DEFAULT_BASE_URL = "https://api.deepseek.com";
    private static final String DEFAULT_MODEL = "deepseek-v4-flash";
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

    public boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }

    public String effectiveBaseUrl() {
        if (baseUrl != null && !baseUrl.isBlank()) {
            return baseUrl.trim();
        }
        return DEFAULT_BASE_URL;
    }

    public String effectiveModel(String requestedModel) {
        if (requestedModel != null && !requestedModel.isBlank()) {
            return requestedModel.trim();
        }
        if (model != null && !model.isBlank()) {
            return model.trim();
        }
        return DEFAULT_MODEL;
    }

    public Duration effectiveTimeout() {
        if (timeout != null) {
            return timeout;
        }
        return DEFAULT_TIMEOUT;
    }
}
