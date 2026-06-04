package com.resume.rag.embedding;

import java.util.List;

public record EmbeddingResponse(
        int textLength,
        int dimension,
        List<Double> embedding,
        List<Double> preview
) {
}
