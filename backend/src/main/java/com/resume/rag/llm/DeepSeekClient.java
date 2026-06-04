package com.resume.rag.llm;

import com.resume.rag.chat.ChatRequest;
import com.resume.rag.retrieval.RetrievedChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class DeepSeekClient {

    private static final Logger log = LoggerFactory.getLogger(DeepSeekClient.class);

    private final LlmProperties properties;
    private final RestClient restClient;

    public DeepSeekClient(LlmProperties properties) {
        this.properties = properties;
        this.restClient = RestClient.builder()
                .baseUrl(properties.effectiveBaseUrl())
                .requestFactory(requestFactory(properties))
                .build();
    }

    public String chat(ChatRequest request) {
        return chat(request, List.of());
    }

    public String chat(ChatRequest request, List<RetrievedChunk> contexts) {
        String requestId = UUID.randomUUID().toString().substring(0, 8);
        String model = properties.effectiveModel(request.model());

        Map<String, Object> payload = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt(contexts)),
                        Map.of("role", "user", "content", request.question())
                ),
                "temperature", request.temperature(),
                "max_tokens", request.maxTokens(),
                "stream", false
        );

        log.info(
                "LLM request started: requestId={}, model={}, baseUrl={}, questionLength={}, maxTokens={}, temperature={}",
                requestId,
                model,
                properties.effectiveBaseUrl(),
                request.question().length(),
                request.maxTokens(),
                request.temperature()
        );

        try {
            Map<?, ?> response = restClient.post()
                    .uri("/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.apiKey().trim())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .onStatus(status -> status.isError(), (httpRequest, httpResponse) -> {
                        String errorBody = readBody(httpResponse.getBody().readAllBytes());
                        log.warn(
                                "LLM request rejected: requestId={}, status={}, body={}",
                                requestId,
                                httpResponse.getStatusCode().value(),
                                errorBody
                        );
                        throw new LlmClientException(
                                "大模型接口返回错误，HTTP " + httpResponse.getStatusCode().value() + "：" + errorBody
                        );
                    })
                    .body(Map.class);

            String answer = extractAnswer(response);
            log.info("LLM request completed: requestId={}, answerLength={}", requestId, answer.length());
            return answer;
        } catch (RestClientException ex) {
            log.warn("LLM request transport failed: requestId={}, error={}", requestId, ex.getMessage());
            throw new LlmClientException("大模型接口调用失败，请检查 API Key、网络、Base URL 或请求参数。", ex);
        }
    }

    private static SimpleClientHttpRequestFactory requestFactory(LlmProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int timeoutMillis = Math.toIntExact(properties.effectiveTimeout().toMillis());
        factory.setConnectTimeout(timeoutMillis);
        factory.setReadTimeout(timeoutMillis);
        return factory;
    }

    private static String extractAnswer(Map<?, ?> response) {
        if (response == null) {
            throw new LlmClientException("大模型接口返回为空。");
        }

        Object choicesValue = response.get("choices");
        if (!(choicesValue instanceof List<?> choices) || choices.isEmpty()) {
            throw new LlmClientException("大模型接口返回中没有 choices。");
        }

        Object firstChoiceValue = choices.getFirst();
        if (!(firstChoiceValue instanceof Map<?, ?> firstChoice)) {
            throw new LlmClientException("大模型接口返回 choices 格式不正确。");
        }

        Object messageValue = firstChoice.get("message");
        if (!(messageValue instanceof Map<?, ?> message)) {
            throw new LlmClientException("大模型接口返回 message 格式不正确。");
        }

        Object contentValue = message.get("content");
        if (contentValue == null || contentValue.toString().isBlank()) {
            throw new LlmClientException("大模型接口返回内容为空。");
        }

        return contentValue.toString();
    }

    private static String systemPrompt(List<RetrievedChunk> contexts) {
        if (contexts.isEmpty()) {
            return "你是一个专业、可靠、简洁的 RAG 知识库助手。当前没有检索到知识库上下文，请直接回答用户问题，并说明该回答未基于知识库引用。";
        }

        StringBuilder builder = new StringBuilder();
        builder.append("你是一个专业、可靠、简洁的 RAG 知识库助手。请优先基于以下知识库片段回答用户问题。");
        builder.append("如果片段不足以回答，请明确说明不足，不要编造。回答末尾用简短文字列出引用来源。\n\n");
        for (int i = 0; i < contexts.size(); i++) {
            RetrievedChunk context = contexts.get(i);
            builder.append("[引用").append(i + 1).append("] ");
            builder.append(context.fileName()).append(" #chunk-").append(context.chunkIndex());
            builder.append("\n").append(context.content()).append("\n\n");
        }
        return builder.toString();
    }

    private static String readBody(byte[] bytes) throws IOException {
        if (bytes == null || bytes.length == 0) {
            return "<empty body>";
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
