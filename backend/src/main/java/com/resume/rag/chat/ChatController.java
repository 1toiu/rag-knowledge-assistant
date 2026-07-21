package com.resume.rag.chat;

import com.resume.rag.common.ApiResponse;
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
    public ApiResponse<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        return ApiResponse.ok(chatService.chat(request));
    }

    @GetMapping("/history")
    public ApiResponse<List<ChatHistoryResponse>> history(
            @RequestParam(defaultValue = "20") int limit
    ) {
        return ApiResponse.ok(chatHistoryStore.findRecent(limit).stream()
                .map(ChatHistoryResponse::from)
                .toList());
    }

    @DeleteMapping("/history")
    public ApiResponse<Integer> clearHistory() {
        return ApiResponse.ok(chatHistoryStore.deleteAll());
    }
}
