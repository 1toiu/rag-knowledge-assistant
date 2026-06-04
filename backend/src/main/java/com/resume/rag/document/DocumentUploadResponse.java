package com.resume.rag.document;

public record DocumentUploadResponse(
        String documentId,
        String fileName,
        String extension,
        long sizeBytes,
        int charCount,
        int chunkCount,
        String preview,
        String status
) {
}
