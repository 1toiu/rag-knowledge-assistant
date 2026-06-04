package com.resume.rag.embedding;

import com.resume.rag.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/embeddings")
public class EmbeddingController {

    private final EmbeddingClient embeddingClient;

    public EmbeddingController(EmbeddingClient embeddingClient) {
        this.embeddingClient = embeddingClient;
    }

    @PostMapping("/debug")
    public ApiResponse<EmbeddingResponse> debug(@Valid @RequestBody EmbeddingRequest request) {
        return ApiResponse.ok(embeddingClient.embed(request.text()));
    }
}
