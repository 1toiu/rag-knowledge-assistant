package com.resume.rag.chat;

public record ChatResponse(
        String answer,
        String model,
        java.util.List<CitationResponse> citations
) {
}
