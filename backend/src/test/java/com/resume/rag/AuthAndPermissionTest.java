package com.resume.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.llm.api-key=")
@AutoConfigureMockMvc
class AuthAndPermissionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void protectedEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/documents"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UP"));
    }

    @Test
    void registerLoginAndChangePasswordFlowWorks() throws Exception {
        String registerResponse = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "student_alpha",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.user.username").value("student_alpha"))
                .andExpect(jsonPath("$.data.user.role").value("USER"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String token = objectMapper.readTree(registerResponse).path("data").path("token").asText();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "student_alpha",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(get("/api/auth/me").with(TestAuthSupport.bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("student_alpha"))
                .andExpect(jsonPath("$.data.role").value("USER"));

        mockMvc.perform(put("/api/auth/password")
                        .with(TestAuthSupport.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "oldPassword": "password123",
                                  "newPassword": "newpassword456"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "student_alpha",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "student_alpha",
                                  "password": "newpassword456"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.username").value("student_alpha"));
    }

    @Test
    void normalUserIsBlockedFromAdminOperations() throws Exception {
        RequestPostProcessor userAuth = TestAuthSupport.userAuth(mockMvc);

        mockMvc.perform(get("/api/documents").with(userAuth))
                .andExpect(status().isOk());

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "user-forbidden.md",
                "text/markdown",
                "普通用户不能直接上传知识库文档".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/documents/upload").file(file).with(userAuth))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(delete("/api/documents/any-id").with(userAuth))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(get("/api/users").with(userAuth))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void adminCanManageUsersAndDisabledTokenIsRejected() throws Exception {
        String registerResponse = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "managed_user",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode regData = objectMapper.readTree(registerResponse).path("data");
        String userId = regData.path("user").path("id").asText();
        String userToken = regData.path("token").asText();

        RequestPostProcessor adminAuth = TestAuthSupport.adminAuth(mockMvc);

        mockMvc.perform(get("/api/users").with(adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].username").value(hasItem("managed_user")))
                .andExpect(jsonPath("$.data[0].passwordHash").doesNotExist());

        mockMvc.perform(put("/api/users/{userId}/role", userId)
                        .with(adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role": "ADMIN"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("ADMIN"));

        mockMvc.perform(get("/api/users").with(TestAuthSupport.bearer(userToken)))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/users/{userId}/status", userId)
                        .with(adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "enabled": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false));

        mockMvc.perform(get("/api/auth/me").with(TestAuthSupport.bearer(userToken)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "managed_user",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void chatHistoryIsIsolatedPerUser() throws Exception {
        String tokenA = registerAndGetToken("history_user_a");
        String tokenB = registerAndGetToken("history_user_b");

        mockMvc.perform(post("/api/chat")
                        .with(TestAuthSupport.bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "question": "用户A的专属提问",
                                  "model": "deepseek-v4-flash",
                                  "temperature": 0.3,
                                  "maxTokens": 512
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/chat")
                        .with(TestAuthSupport.bearer(tokenB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "question": "用户B的专属提问",
                                  "model": "deepseek-v4-flash",
                                  "temperature": 0.3,
                                  "maxTokens": 512
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/chat/history").with(TestAuthSupport.bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].question").value("用户A的专属提问"));

        mockMvc.perform(get("/api/chat/history").with(TestAuthSupport.bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].question").value("用户B的专属提问"));

        mockMvc.perform(delete("/api/chat/history").with(TestAuthSupport.bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(1));

        mockMvc.perform(get("/api/chat/history").with(TestAuthSupport.bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        mockMvc.perform(get("/api/chat/history").with(TestAuthSupport.bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].question").value("用户B的专属提问"));
    }

    private String registerAndGetToken(String username) throws Exception {
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "%s",
                                  "password": "password123"
                                }
                                """.formatted(username)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response).path("data").path("token").asText();
    }
}
