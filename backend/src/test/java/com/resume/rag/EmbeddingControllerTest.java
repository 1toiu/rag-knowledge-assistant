package com.resume.rag;

import com.resume.rag.embedding.EmbeddingClient;
import com.resume.rag.embedding.EmbeddingResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.llm.api-key=")
@AutoConfigureMockMvc
class EmbeddingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private EmbeddingClient embeddingClient;

    @Test
    void debugReturnsEmbedding() throws Exception {
        RequestPostProcessor auth = TestAuthSupport.userAuth(mockMvc);
        when(embeddingClient.embed(eq("RAG 检索")))
                .thenReturn(new EmbeddingResponse(
                        6,
                        4,
                        List.of(0.1, 0.2, 0.3, 0.4),
                        List.of(0.1, 0.2, 0.3, 0.4)
                ));

        mockMvc.perform(post("/api/embeddings/debug")
                        .with(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "RAG 检索"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.textLength").value(6))
                .andExpect(jsonPath("$.data.dimension").value(4))
                .andExpect(jsonPath("$.data.preview.length()").value(4));
    }
}
