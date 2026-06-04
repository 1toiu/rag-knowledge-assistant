package com.resume.rag.document;

public record DocumentChunk(
        String id,
        String documentId,
        int index,
        int startOffset,
        int endOffset,
        int charCount,
        String content
) {
}
