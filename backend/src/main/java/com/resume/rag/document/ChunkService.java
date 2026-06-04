package com.resume.rag.document;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ChunkService {

    private static final int DEFAULT_CHUNK_SIZE = 500;
    private static final int DEFAULT_OVERLAP = 80;

    public List<DocumentChunk> split(String documentId, String content) {
        String normalized = normalize(content);
        if (normalized.isBlank()) {
            return List.of();
        }

        List<DocumentChunk> chunks = new ArrayList<>();
        int start = 0;
        int index = 0;

        while (start < normalized.length()) {
            int end = Math.min(start + DEFAULT_CHUNK_SIZE, normalized.length());
            String chunkContent = normalized.substring(start, end);
            chunks.add(new DocumentChunk(
                    UUID.randomUUID().toString(),
                    documentId,
                    index,
                    start,
                    end,
                    chunkContent.length(),
                    chunkContent
            ));

            if (end == normalized.length()) {
                break;
            }
            start = Math.max(0, end - DEFAULT_OVERLAP);
            index++;
        }

        return chunks;
    }

    private static String normalize(String content) {
        return content.replace("\r\n", "\n")
                .replace('\r', '\n')
                .replaceAll("[ \t]+", " ")
                .trim();
    }
}
