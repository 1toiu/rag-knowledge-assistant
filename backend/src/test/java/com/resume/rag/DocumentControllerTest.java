package com.resume.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.llm.api-key=")
@AutoConfigureMockMvc
class DocumentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void uploadAcceptsMarkdownFile() throws Exception {
        RequestPostProcessor auth = TestAuthSupport.adminAuth(mockMvc);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "notes.md",
                "text/markdown",
                "# RAG notes".getBytes()
        );

        mockMvc.perform(multipart("/api/documents/upload").file(file).with(auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.documentId").exists())
                .andExpect(jsonPath("$.data.fileName").value("notes.md"))
                .andExpect(jsonPath("$.data.extension").value("md"))
                .andExpect(jsonPath("$.data.charCount").value(11))
                .andExpect(jsonPath("$.data.chunkCount").value(1))
                .andExpect(jsonPath("$.data.preview").value("# RAG notes"))
                .andExpect(jsonPath("$.data.status").value("PARSED"));
    }

    @Test
    void uploadRejectsUnsupportedFile() throws Exception {
        RequestPostProcessor auth = TestAuthSupport.adminAuth(mockMvc);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "image.png",
                "image/png",
                new byte[]{1, 2, 3}
        );

        mockMvc.perform(multipart("/api/documents/upload").file(file).with(auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void uploadRejectsDuplicateFileName() throws Exception {
        RequestPostProcessor auth = TestAuthSupport.adminAuth(mockMvc);
        MockMultipartFile firstFile = new MockMultipartFile(
                "file",
                "duplicate-notes.md",
                "text/markdown",
                "# First version".getBytes(StandardCharsets.UTF_8)
        );
        MockMultipartFile duplicateFile = new MockMultipartFile(
                "file",
                "duplicate-notes.md",
                "text/markdown",
                "# Second version".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/documents/upload").file(firstFile).with(auth))
                .andExpect(status().isOk());

        mockMvc.perform(multipart("/api/documents/upload").file(duplicateFile).with(auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("已存在同名文档，请先删除旧文档或修改文件名后再上传。"));
    }

    @Test
    void uploadSplitsLongTextIntoChunks() throws Exception {
        RequestPostProcessor auth = TestAuthSupport.adminAuth(mockMvc);
        String text = "RAG ".repeat(260);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "long-notes.txt",
                "text/plain",
                text.getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/documents/upload").file(file).with(auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.chunkCount").value(greaterThan(1)));
    }

    @Test
    void listReturnsUploadedDocuments() throws Exception {
        RequestPostProcessor auth = TestAuthSupport.adminAuth(mockMvc);
        String fileName = "list-notes.md";
        MockMultipartFile file = new MockMultipartFile(
                "file",
                fileName,
                "text/markdown",
                "# List notes".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/documents/upload").file(file).with(auth))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/documents").with(auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[*].fileName").value(hasItem(fileName)));
    }

    @Test
    void deleteRemovesDocumentAndChunks() throws Exception {
        RequestPostProcessor auth = TestAuthSupport.adminAuth(mockMvc);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "delete-notes.md",
                "text/markdown",
                "# Delete notes".getBytes(StandardCharsets.UTF_8)
        );

        String uploadJson = mockMvc.perform(multipart("/api/documents/upload").file(file).with(auth))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode uploadResult = objectMapper.readTree(uploadJson);
        String documentId = uploadResult.path("data").path("documentId").asText();

        mockMvc.perform(delete("/api/documents/{documentId}", documentId).with(auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/documents/{documentId}/chunks", documentId).with(auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }
}
