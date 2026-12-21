package com.resume.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

final class TestAuthSupport {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private TestAuthSupport() {
    }

    static String loginToken(MockMvc mockMvc, String username, String password) throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "%s",
                                  "password": "%s"
                                }
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode root = OBJECT_MAPPER.readTree(response);
        return root.path("data").path("token").asText();
    }

    static RequestPostProcessor bearer(String token) {
        return request -> {
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            return request;
        };
    }

    static RequestPostProcessor adminAuth(MockMvc mockMvc) throws Exception {
        return bearer(loginToken(mockMvc, "admin", "admin123"));
    }

    static RequestPostProcessor userAuth(MockMvc mockMvc) throws Exception {
        return bearer(loginToken(mockMvc, "user", "user123"));
    }
}
