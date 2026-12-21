package com.resume.rag;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.llm.api-key=")
@AutoConfigureMockMvc
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void chatReturnsMockAnswer() throws Exception {
        RequestPostProcessor auth = TestAuthSupport.adminAuth(mockMvc);
        String body = """
                {
                  "question": "RAG 项目的核心流程是什么？",
                  "model": "deepseek-v4-flash",
                  "temperature": 0.7,
                  "maxTokens": 1024
                }
                """;

        mockMvc.perform(post("/api/chat")
                        .with(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.model").value("deepseek-v4-flash"))
                .andExpect(jsonPath("$.data.answer").exists());
    }

    @Test
    void chatReturnsCitationWhenUploadedDocumentMatchesQuestion() throws Exception {
        RequestPostProcessor auth = TestAuthSupport.adminAuth(mockMvc);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "rag-notes.md",
                "text/markdown",
                "RAG 的核心流程包括文档解析、文本切分、检索召回和大模型生成回答。".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/documents/upload").file(file).with(auth))
                .andExpect(status().isOk());

        String body = """
                {
                  "question": "RAG 的核心流程是什么？",
                  "model": "deepseek-v4-flash",
                  "temperature": 0.3,
                  "maxTokens": 512
                }
                """;

        mockMvc.perform(post("/api/chat")
                        .with(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.citations[0].fileName").value("rag-notes.md"))
                .andExpect(jsonPath("$.data.citations[0].chunkIndex").value(0))
                .andExpect(jsonPath("$.data.citations[0].score").exists())
                .andExpect(jsonPath("$.data.citations[0].preview").exists());
    }

    @Test
    void chatHistoryCanBeListedAndCleared() throws Exception {
        RequestPostProcessor auth = TestAuthSupport.adminAuth(mockMvc);
        mockMvc.perform(delete("/api/chat/history").with(auth))
                .andExpect(status().isOk());

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "history-citation.md",
                "text/markdown",
                "historysnapshotkeyword 用于验证问答历史能够恢复引用来源。".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/documents/upload").file(file).with(auth))
                .andExpect(status().isOk());

        String body = """
                {
                  "question": "historysnapshotkeyword",
                  "model": "deepseek-v4-flash",
                  "temperature": 0.3,
                  "maxTokens": 512
                }
                """;

        mockMvc.perform(post("/api/chat")
                        .with(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/chat/history").with(auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].question").value("historysnapshotkeyword"))
                .andExpect(jsonPath("$.data[0].answer").exists())
                .andExpect(jsonPath("$.data[0].model").value("deepseek-v4-flash"))
                .andExpect(jsonPath("$.data[0].citationCount").value(1))
                .andExpect(jsonPath("$.data[0].citations[0].fileName").value("history-citation.md"))
                .andExpect(jsonPath("$.data[0].citations[0].chunkIndex").value(0));

        mockMvc.perform(delete("/api/chat/history").with(auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
