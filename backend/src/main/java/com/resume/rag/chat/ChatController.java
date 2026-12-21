package com.resume.rag.chat;

import com.resume.rag.auth.AuthContext;
import com.resume.rag.auth.AuthUser;
import com.resume.rag.common.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;
    private final ChatHistoryStore chatHistoryStore;

    public ChatController(ChatService chatService, ChatHistoryStore chatHistoryStore) {
        this.chatService = chatService;
        this.chatHistoryStore = chatHistoryStore;
    }

    @PostMapping
    public ApiResponse<ChatResponse> chat(
            @Valid @RequestBody ChatRequest request,
            HttpServletRequest httpRequest
    ) {
        AuthUser currentUser = AuthContext.requireUser(httpRequest);
        return ApiResponse.ok(chatService.chat(request, currentUser.id()));
    }

    @GetMapping("/history")
    public ApiResponse<List<ChatHistoryResponse>> history(
            @RequestParam(defaultValue = "20") int limit,
            HttpServletRequest httpRequest
    ) {
        AuthUser currentUser = AuthContext.requireUser(httpRequest);
        return ApiResponse.ok(chatHistoryStore.findRecentByUser(currentUser.id(), limit).stream()
                .map(ChatHistoryResponse::from)
                .toList());
    }

    @DeleteMapping("/history")
    public ApiResponse<Integer> clearHistory(HttpServletRequest httpRequest) {
        AuthUser currentUser = AuthContext.requireUser(httpRequest);
        return ApiResponse.ok(chatHistoryStore.deleteByUser(currentUser.id()));
    }
}
