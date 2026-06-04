package com.resume.rag.embedding;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmbeddingRequest(
        @NotBlank(message = "text 不能为空")
        @Size(max = 4000, message = "text 不能超过 4000 个字符")
        String text
) {
}
