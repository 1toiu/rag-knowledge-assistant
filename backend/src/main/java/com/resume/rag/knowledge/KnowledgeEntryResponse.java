package com.resume.rag.knowledge;

import java.time.Instant;
import java.util.List;

public record KnowledgeEntryResponse(
        String id,
        String title,
        String content,
        String preview,
        String categoryId,
        String categoryName,
        List<TagBrief> tags,
        String authorId,
        String authorName,
        String documentId,
        int chunkCount,
        Instant createdAt,
        Instant updatedAt
) {
}
