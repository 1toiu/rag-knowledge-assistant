package com.resume.rag.chat;

import java.time.Instant;
import java.util.List;

public record ChatHistoryResponse(
        String id,
        String question,
        String answer,
        String model,
        int citationCount,
        Instant createdAt,
        List<CitationResponse> citations
) {
    public static ChatHistoryResponse from(ChatHistoryRecord record) {
        return new ChatHistoryResponse(
                record.id(),
                record.question(),
                record.answer(),
                record.model(),
                record.citationCount(),
                record.createdAt(),
                record.citations()
        );
    }
}
