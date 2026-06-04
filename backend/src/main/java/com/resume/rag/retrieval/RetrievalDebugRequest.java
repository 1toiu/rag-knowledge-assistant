package com.resume.rag.retrieval;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record RetrievalDebugRequest(
        @NotBlank(message = "question cannot be blank")
        String question,

        @Min(value = 1, message = "topK must be >= 1")
        @Max(value = 10, message = "topK must be <= 10")
        int topK
) {
    public int effectiveTopK() {
        return topK <= 0 ? 3 : topK;
    }
}
