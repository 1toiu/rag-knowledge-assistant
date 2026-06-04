package com.resume.rag.chat;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record ChatRequest(
        @NotBlank(message = "question cannot be blank")
        String question,

        @NotBlank(message = "model cannot be blank")
        String model,

        @DecimalMin(value = "0.0", message = "temperature must be >= 0")
        @DecimalMax(value = "2.0", message = "temperature must be <= 2")
        double temperature,

        @Min(value = 128, message = "maxTokens must be >= 128")
        @Max(value = 8192, message = "maxTokens must be <= 8192")
        int maxTokens
) {
}
