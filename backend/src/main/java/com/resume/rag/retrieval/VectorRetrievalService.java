package com.resume.rag.retrieval;

import com.resume.rag.document.DocumentChunk;
import com.resume.rag.document.DocumentRecord;
import com.resume.rag.document.DocumentStore;
import com.resume.rag.embedding.EmbeddingClient;
import com.resume.rag.embedding.EmbeddingResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class VectorRetrievalService {

    private static final Logger log = LoggerFactory.getLogger(VectorRetrievalService.class);

    private final DocumentStore documentStore;
    private final EmbeddingClient embeddingClient;

    public VectorRetrievalService(DocumentStore documentStore, EmbeddingClient embeddingClient) {
        this.documentStore = documentStore;
        this.embeddingClient = embeddingClient;
    }

    public VectorRetrievalDebugResponse retrieve(String question, int topK) {
        EmbeddingResponse questionEmbedding = embeddingClient.embed(question);
        List<Double> questionVector = questionEmbedding.embedding();

        List<VectorRetrievedChunk> matches = new ArrayList<>();
        int scannedChunkCount = 0;

        for (DocumentRecord document : documentStore.findAll()) {
            for (DocumentChunk chunk : document.chunks()) {
                scannedChunkCount++;
                EmbeddingResponse chunkEmbedding = embeddingClient.embed(chunk.content());
                double score = cosineSimilarity(questionVector, chunkEmbedding.embedding());
                matches.add(new VectorRetrievedChunk(
                        document.id(),
                        chunk.id(),
                        document.fileName(),
                        chunk.index(),
                        round(score),
                        chunk.content()
                ));
            }
        }

        List<VectorRetrievedChunk> results = matches.stream()
                .sorted(Comparator.comparingDouble(VectorRetrievedChunk::score).reversed())
                .limit(Math.max(1, topK))
                .toList();

        log.info(
                "Vector retrieval completed: questionLength={}, topK={}, scannedChunks={}, matchedChunks={}, dimension={}",
                question.length(),
                topK,
                scannedChunkCount,
                results.size(),
                questionEmbedding.dimension()
        );

        return new VectorRetrievalDebugResponse(
                question,
                topK,
                results.size(),
                scannedChunkCount,
                questionEmbedding.dimension(),
                results
        );
    }

    private static double cosineSimilarity(List<Double> left, List<Double> right) {
        int size = Math.min(left.size(), right.size());
        if (size == 0) {
            return 0;
        }

        double dot = 0;
        double leftNorm = 0;
        double rightNorm = 0;
        for (int i = 0; i < size; i++) {
            double leftValue = left.get(i);
            double rightValue = right.get(i);
            dot += leftValue * rightValue;
            leftNorm += leftValue * leftValue;
            rightNorm += rightValue * rightValue;
        }

        if (leftNorm == 0 || rightNorm == 0) {
            return 0;
        }
        return dot / (Math.sqrt(leftNorm) * Math.sqrt(rightNorm));
    }

    private static double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
