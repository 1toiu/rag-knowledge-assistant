package com.resume.rag.retrieval;

import com.resume.rag.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/retrieval")
public class RetrievalController {

    private final RetrievalService retrievalService;
    private final VectorRetrievalService vectorRetrievalService;

    public RetrievalController(RetrievalService retrievalService, VectorRetrievalService vectorRetrievalService) {
        this.retrievalService = retrievalService;
        this.vectorRetrievalService = vectorRetrievalService;
    }

    @PostMapping("/debug")
    public ApiResponse<RetrievalDebugResponse> debug(@Valid @RequestBody RetrievalDebugRequest request) {
        List<RetrievedChunk> matches = retrievalService.retrieve(request.question(), request.effectiveTopK());
        return ApiResponse.ok(new RetrievalDebugResponse(
                request.question(),
                request.effectiveTopK(),
                matches.size(),
                matches
        ));
    }

    @PostMapping("/vector-debug")
    public ApiResponse<VectorRetrievalDebugResponse> vectorDebug(@Valid @RequestBody RetrievalDebugRequest request) {
        return ApiResponse.ok(vectorRetrievalService.retrieve(request.question(), request.effectiveTopK()));
    }
}
