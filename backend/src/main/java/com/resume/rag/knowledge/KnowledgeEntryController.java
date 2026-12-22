package com.resume.rag.knowledge;

import com.resume.rag.auth.AuthContext;
import com.resume.rag.auth.AuthUser;
import com.resume.rag.common.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/knowledge-entries")
public class KnowledgeEntryController {

    private final KnowledgeEntryService knowledgeEntryService;

    public KnowledgeEntryController(KnowledgeEntryService knowledgeEntryService) {
        this.knowledgeEntryService = knowledgeEntryService;
    }

    @GetMapping
    public ApiResponse<List<KnowledgeEntryResponse>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String tagId
    ) {
        return ApiResponse.ok(knowledgeEntryService.list(keyword, categoryId, tagId));
    }

    @GetMapping("/{entryId}")
    public ApiResponse<KnowledgeEntryResponse> detail(@PathVariable String entryId) {
        return ApiResponse.ok(knowledgeEntryService.getById(entryId));
    }

    @PostMapping
    public ApiResponse<KnowledgeEntryResponse> create(
            @Valid @RequestBody KnowledgeEntryRequest request,
            HttpServletRequest httpRequest
    ) {
        AuthUser author = AuthContext.requireUser(httpRequest);
        return ApiResponse.ok(knowledgeEntryService.create(request, author));
    }

    @PutMapping("/{entryId}")
    public ApiResponse<KnowledgeEntryResponse> update(
            @PathVariable String entryId,
            @Valid @RequestBody KnowledgeEntryRequest request
    ) {
        return ApiResponse.ok(knowledgeEntryService.update(entryId, request));
    }

    @DeleteMapping("/{entryId}")
    public ApiResponse<Void> delete(@PathVariable String entryId) {
        knowledgeEntryService.delete(entryId);
        return ApiResponse.ok(null);
    }
}
