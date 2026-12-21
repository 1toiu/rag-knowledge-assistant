package com.resume.rag;

import com.resume.rag.embedding.EmbeddingClient;
import com.resume.rag.embedding.EmbeddingResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.llm.api-key=")
@AutoConfigureMockMvc
class VectorRetrievalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private EmbeddingClient embeddingClient;

    @Test
    void vectorDebugReturnsSimilarityMatches() throws Exception {
        RequestPostProcessor adminAuth = TestAuthSupport.adminAuth(mockMvc);
        when(embeddingClient.embed(anyString()))
                .thenReturn(new EmbeddingResponse(
                        10,
                        3,
                        List.of(1.0, 0.0, 0.0),
                        List.of(1.0, 0.0, 0.0)
                ));

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "vector-notes.md",
                "text/markdown",
                "RAG 使用 embedding 做相似度检索。".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/documents/upload").file(file).with(adminAuth))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/retrieval/vector-debug")
                        .with(TestAuthSupport.userAuth(mockMvc))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "question": "embedding 检索",
                                  "topK": 1
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.dimension").value(3))
                .andExpect(jsonPath("$.data.scannedChunkCount").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.matchedCount").value(1))
                .andExpect(jsonPath("$.data.matches[0].fileName").value("vector-notes.md"))
                .andExpect(jsonPath("$.data.matches[0].score").value(1.0));
    }
}
