package com.resume.rag.chat;

import java.time.Instant;
import java.util.List;

public record ChatHistoryRecord(
        String id,
        String question,
        String answer,
        String model,
        int citationCount,
        Instant createdAt,
        List<CitationResponse> citations
) {
}
