package com.resume.rag.knowledge;

import com.resume.rag.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tags")
public class TagController {

    private final TagService tagService;

    public TagController(TagService tagService) {
        this.tagService = tagService;
    }

    @GetMapping
    public ApiResponse<List<TagResponse>> list() {
        return ApiResponse.ok(tagService.list());
    }

    @PostMapping
    public ApiResponse<TagResponse> create(@Valid @RequestBody TagRequest request) {
        return ApiResponse.ok(tagService.create(request));
    }

    @PutMapping("/{tagId}")
    public ApiResponse<TagResponse> update(
            @PathVariable String tagId,
            @Valid @RequestBody TagRequest request
    ) {
        return ApiResponse.ok(tagService.update(tagId, request));
    }

    @DeleteMapping("/{tagId}")
    public ApiResponse<Void> delete(@PathVariable String tagId) {
        tagService.delete(tagId);
        return ApiResponse.ok(null);
    }
}
