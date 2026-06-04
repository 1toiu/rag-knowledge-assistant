package com.resume.rag.retrieval;

import java.util.List;

public record VectorRetrievalDebugResponse(
        String question,
        int topK,
        int matchedCount,
        int scannedChunkCount,
        int dimension,
        List<VectorRetrievedChunk> matches
) {
}
