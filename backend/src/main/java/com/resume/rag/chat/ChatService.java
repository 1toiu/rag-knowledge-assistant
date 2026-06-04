package com.resume.rag.chat;

import com.resume.rag.llm.DeepSeekClient;
import com.resume.rag.llm.LlmProperties;
import com.resume.rag.retrieval.RetrievalService;
import com.resume.rag.retrieval.RetrievedChunk;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ChatService {

    private final LlmProperties llmProperties;
    private final DeepSeekClient deepSeekClient;
    private final RetrievalService retrievalService;

    public ChatService(
            LlmProperties llmProperties,
            DeepSeekClient deepSeekClient,
            RetrievalService retrievalService
    ) {
        this.llmProperties = llmProperties;
        this.deepSeekClient = deepSeekClient;
        this.retrievalService = retrievalService;
    }

    public ChatResponse chat(ChatRequest request) {
        List<RetrievedChunk> contexts = retrievalService.retrieve(request.question());

        if (llmProperties.hasApiKey()) {
            return new ChatResponse(
                    deepSeekClient.chat(request, contexts),
                    llmProperties.effectiveModel(request.model()),
                    citationResponses(contexts)
            );
        }

        String answer = """
                这是一个模拟 AI 回答。当前后端已经收到你的问题：“%s”。

                下一步会把这里替换成真实的大模型 API 调用：后端会组装 model、messages、temperature、max_tokens 等参数，请求 DeepSeek 或兼容 OpenAI 格式的接口。
                """.formatted(request.question().trim());

        return new ChatResponse(
                answer,
                llmProperties.effectiveModel(request.model()),
                citationResponses(contexts)
        );
    }

    private static List<CitationResponse> citationResponses(List<RetrievedChunk> contexts) {
        return contexts.stream()
                .map(context -> new CitationResponse(
                        context.documentId(),
                        context.chunkId(),
                        context.fileName(),
                        context.chunkIndex(),
                        context.score(),
                        previewOf(context.content())
                ))
                .toList();
    }

    private static String previewOf(String content) {
        String normalized = content.replaceAll("\\s+", " ").trim();
        if (normalized.length() <= 180) {
            return normalized;
        }
        return normalized.substring(0, 180) + "...";
    }
}
