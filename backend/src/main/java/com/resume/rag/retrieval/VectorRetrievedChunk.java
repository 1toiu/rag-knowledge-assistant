package com.resume.rag.retrieval;

public record VectorRetrievedChunk(
        String documentId,
        String chunkId,
        String fileName,
        int chunkIndex,
        double score,
        String content
) {
}
