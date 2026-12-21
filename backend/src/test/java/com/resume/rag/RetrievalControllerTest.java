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

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.llm.api-key=")
@AutoConfigureMockMvc
class RetrievalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void debugReturnsMatchedChunksWithoutCallingLlm() throws Exception {
        RequestPostProcessor adminAuth = TestAuthSupport.adminAuth(mockMvc);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "retrieval-notes.md",
                "text/markdown",
                "RAG 检索调试可以帮助判断是检索问题还是模型生成问题。".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/documents/upload").file(file).with(adminAuth))
                .andExpect(status().isOk());

        String body = """
                {
                  "question": "检索调试有什么用？",
                  "topK": 3
                }
                """;

        mockMvc.perform(post("/api/retrieval/debug")
                        .with(TestAuthSupport.userAuth(mockMvc))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.matchedCount").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.matches[0].fileName").value("retrieval-notes.md"));
    }
}
