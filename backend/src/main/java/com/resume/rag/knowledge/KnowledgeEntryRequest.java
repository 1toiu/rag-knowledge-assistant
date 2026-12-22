package com.resume.rag.knowledge;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record KnowledgeEntryRequest(
        @NotBlank(message = "知识标题不能为空")
        @Size(max = 255, message = "知识标题不能超过 255 个字符")
        String title,

        @NotBlank(message = "知识正文不能为空")
        String content,

        String categoryId,

        List<String> tagIds
) {
}
