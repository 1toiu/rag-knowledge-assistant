package com.resume.rag.document;

import java.time.Instant;

public record DocumentSummaryResponse(
        String documentId,
        String fileName,
        String extension,
        long sizeBytes,
        int charCount,
        int chunkCount,
        String preview,
        Instant uploadedAt,
        String status
) {
}
