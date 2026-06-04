package com.resume.rag.retrieval;

import java.util.List;

public record RetrievalDebugResponse(
        String question,
        int topK,
        int matchedCount,
        List<RetrievedChunk> matches
) {
}
