package com.resume.rag.embedding;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;

@Component
public class EmbeddingClient {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingClient.class);

    private final EmbeddingProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public EmbeddingClient(EmbeddingProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder()
                .baseUrl(properties.effectiveBaseUrl())
                .requestFactory(requestFactory(properties))
                .build();
    }

    public EmbeddingResponse embed(String text) {
        log.info(
                "Embedding request started: baseUrl={}, textLength={}",
                properties.effectiveBaseUrl(),
                text.length()
        );

        try {
            byte[] payload = objectMapper.writeValueAsBytes(Map.of("text", text));
            Map<?, ?> response = restClient.post()
                    .uri("/embed")
                    .contentType(MediaType.APPLICATION_JSON)
                    .contentLength(payload.length)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);

            EmbeddingResponse embedding = parseResponse(response);
            log.info(
                    "Embedding request completed: dimension={}, textLength={}",
                    embedding.dimension(),
                    embedding.textLength()
            );
            return embedding;
        } catch (JsonProcessingException ex) {
            throw new EmbeddingClientException("构造 embedding 请求体失败。", ex);
        } catch (RestClientResponseException ex) {
            log.warn("Embedding service returned error {}: {}", ex.getStatusCode(), ex.getResponseBodyAsString());
            throw new EmbeddingClientException(
                    "Python embedding 服务返回错误（HTTP " + ex.getStatusCode().value() + "），请查看 8001 端口服务日志。",
                    ex
            );
        } catch (RestClientException ex) {
            log.warn("Embedding request failed: {}", ex.getMessage());
            throw new EmbeddingClientException("Python embedding 服务调用失败，请确认 8001 端口服务已启动。", ex);
        }
    }

    private static EmbeddingResponse parseResponse(Map<?, ?> response) {
        if (response == null || Boolean.FALSE.equals(response.get("success"))) {
            throw new EmbeddingClientException("Python embedding 服务返回失败。");
        }

        Object values = response.get("embedding");
        if (!(values instanceof List<?> rawEmbedding)) {
            throw new EmbeddingClientException("Python embedding 服务返回格式不正确。");
        }

        List<Double> embedding = rawEmbedding.stream()
                .map(value -> Double.parseDouble(value.toString()))
                .toList();
        Object textLengthValue = response.get("textLength");
        Object dimensionValue = response.get("dimension");
        int textLength = textLengthValue == null ? 0 : Integer.parseInt(textLengthValue.toString());
        int dimension = dimensionValue == null ? embedding.size() : Integer.parseInt(dimensionValue.toString());
        List<Double> preview = embedding.stream().limit(8).toList();

        return new EmbeddingResponse(textLength, dimension, embedding, preview);
    }

    private static SimpleClientHttpRequestFactory requestFactory(EmbeddingProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int timeoutMillis = Math.toIntExact(properties.effectiveTimeout().toMillis());
        factory.setConnectTimeout(timeoutMillis);
        factory.setReadTimeout(timeoutMillis);
        return factory;
    }
}
