package com.resume.rag.chat;

public record CitationResponse(
        String documentId,
        String chunkId,
        String fileName,
        int chunkIndex,
        int score,
        String preview
) {
}
