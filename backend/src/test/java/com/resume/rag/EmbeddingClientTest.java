package com.resume.rag;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.resume.rag.embedding.EmbeddingClient;
import com.resume.rag.embedding.EmbeddingProperties;
import com.resume.rag.embedding.EmbeddingResponse;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmbeddingClientTest {

    @Test
    void embedSendsContentLengthHeaderAndParsesVector() throws Exception {
        AtomicReference<String> receivedContentLength = new AtomicReference<>();
        AtomicReference<String> receivedBody = new AtomicReference<>();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/embed", exchange -> {
            receivedContentLength.set(exchange.getRequestHeaders().getFirst("Content-Length"));
            byte[] reqBytes = exchange.getRequestBody().readAllBytes();
            receivedBody.set(new String(reqBytes, StandardCharsets.UTF_8));

            byte[] respBytes = """
                    {"success":true,"textLength":6,"dimension":3,"embedding":[0.5,0.5,0.7071]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, respBytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(respBytes);
            }
        });
        server.start();

        try {
            EmbeddingProperties props = new EmbeddingProperties(
                    "http://127.0.0.1:" + server.getAddress().getPort(),
                    Duration.ofSeconds(5)
            );
            EmbeddingClient client = new EmbeddingClient(props, new ObjectMapper());

            EmbeddingResponse result = client.embed("RAG 检索");

            assertNotNull(receivedContentLength.get());
            assertTrue(Integer.parseInt(receivedContentLength.get()) > 0);
            assertTrue(receivedBody.get().contains("RAG 检索"));
            assertEquals(3, result.dimension());
            assertEquals(6, result.textLength());
        } finally {
            server.stop(0);
        }
    }
}
