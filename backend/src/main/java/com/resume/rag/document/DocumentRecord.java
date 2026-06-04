package com.resume.rag.document;

import java.time.Instant;
import java.util.List;

public record DocumentRecord(
        String id,
        String fileName,
        String extension,
        long sizeBytes,
        int charCount,
        String content,
        List<DocumentChunk> chunks,
        Instant uploadedAt
) {
}
