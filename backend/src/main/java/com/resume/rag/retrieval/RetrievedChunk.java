package com.resume.rag.retrieval;

public record RetrievedChunk(
        String documentId,
        String chunkId,
        String fileName,
        int chunkIndex,
        int score,
        String content
) {
}
