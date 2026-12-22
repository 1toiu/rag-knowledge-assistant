package com.resume.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.llm.api-key=")
@AutoConfigureMockMvc
class KnowledgeManagementTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void categoryTagAndEntryCrudSyncsSearchableContentAndFilters() throws Exception {
        RequestPostProcessor adminAuth = TestAuthSupport.adminAuth(mockMvc);
        RequestPostProcessor userAuth = TestAuthSupport.userAuth(mockMvc);

        String catJson = mockMvc.perform(post("/api/categories")
                        .with(adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "毕业设计规范" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("毕业设计规范"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String categoryId = objectMapper.readTree(catJson).path("data").path("id").asText();

        mockMvc.perform(post("/api/categories")
                        .with(adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "毕业设计规范" }
                                """))
                .andExpect(status().isBadRequest());

        String tag1Json = mockMvc.perform(post("/api/tags")
                        .with(adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "答辩准备" }
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String tag1Id = objectMapper.readTree(tag1Json).path("data").path("id").asText();

        String tag2Json = mockMvc.perform(post("/api/tags")
                        .with(adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "论文格式" }
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String tag2Id = objectMapper.readTree(tag2Json).path("data").path("id").asText();

        String entryJson = mockMvc.perform(post("/api/knowledge-entries")
                        .with(adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "答辩演示 checklist",
                                  "content": "kbsyncalpha99：答辩前需要检查 MySQL 服务和演示文档。",
                                  "categoryId": "%s",
                                  "tagIds": ["%s", "%s"]
                                }
                                """.formatted(categoryId, tag1Id, tag2Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("答辩演示 checklist"))
                .andExpect(jsonPath("$.data.categoryName").value("毕业设计规范"))
                .andExpect(jsonPath("$.data.tags.length()").value(2))
                .andExpect(jsonPath("$.data.documentId").isNotEmpty())
                .andExpect(jsonPath("$.data.chunkCount").value(greaterThanOrEqualTo(1)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode entryData = objectMapper.readTree(entryJson).path("data");
        String entryId = entryData.path("id").asText();

        // Uploaded documents list must NOT mix internal synced entry documents
        mockMvc.perform(get("/api/documents").with(userAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].fileName").value(not(hasItem("[知识条目] 答辩演示 checklist"))));

        // Normal user can filter by keyword, category, and tag
        mockMvc.perform(get("/api/knowledge-entries")
                        .with(userAuth)
                        .param("keyword", "kbsyncalpha99")
                        .param("categoryId", categoryId)
                        .param("tagId", tag1Id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(entryId));

        // Retrieval debug immediately finds the newly created entry
        mockMvc.perform(post("/api/retrieval/debug")
                        .with(userAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "question": "kbsyncalpha99", "topK": 3 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.matchedCount").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.matches[0].fileName").value("[知识条目] 答辩演示 checklist"));

        // Update entry content and verify searchable chunks are updated immediately
        mockMvc.perform(put("/api/knowledge-entries/{entryId}", entryId)
                        .with(adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "答辩演示清单（修订版）",
                                  "content": "kbsyncbeta88：修订后补充了权限边界与问答历史隔离演示。",
                                  "categoryId": "%s",
                                  "tagIds": ["%s"]
                                }
                                """.formatted(categoryId, tag2Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("答辩演示清单（修订版）"))
                .andExpect(jsonPath("$.data.tags.length()").value(1));

        mockMvc.perform(post("/api/retrieval/debug")
                        .with(userAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "question": "kbsyncalpha99", "topK": 3 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.matchedCount").value(0));

        mockMvc.perform(post("/api/retrieval/debug")
                        .with(userAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "question": "kbsyncbeta88", "topK": 3 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.matchedCount").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.matches[0].fileName").value("[知识条目] 答辩演示清单（修订版）"));

        // Deleting category and tag preserves knowledge entry content
        mockMvc.perform(delete("/api/categories/{id}", categoryId).with(adminAuth))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/tags/{id}", tag2Id).with(adminAuth))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/knowledge-entries/{id}", entryId).with(userAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.categoryId").isEmpty())
                .andExpect(jsonPath("$.data.tags.length()").value(0))
                .andExpect(jsonPath("$.data.content").value("kbsyncbeta88：修订后补充了权限边界与问答历史隔离演示。"));

        // Deleting entry removes its synced searchable chunks
        mockMvc.perform(delete("/api/knowledge-entries/{id}", entryId).with(adminAuth))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/retrieval/debug")
                        .with(userAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "question": "kbsyncbeta88", "topK": 3 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.matchedCount").value(0));

        // Cleanup remaining tag1
        mockMvc.perform(delete("/api/tags/{id}", tag1Id).with(adminAuth))
                .andExpect(status().isOk());
    }

    @Test
    void normalUserCannotModifyCategoriesTagsOrEntries() throws Exception {
        RequestPostProcessor userAuth = TestAuthSupport.userAuth(mockMvc);

        mockMvc.perform(get("/api/categories").with(userAuth))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/tags").with(userAuth))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/knowledge-entries").with(userAuth))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/categories")
                        .with(userAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "无权分类" }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/tags")
                        .with(userAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "无权标签" }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/knowledge-entries")
                        .with(userAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "无权条目", "content": "正文" }
                                """))
                .andExpect(status().isForbidden());
    }
}
