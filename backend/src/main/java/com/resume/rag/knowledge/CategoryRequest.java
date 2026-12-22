package com.resume.rag.knowledge;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank(message = "分类名称不能为空")
        @Size(max = 100, message = "分类名称不能超过 100 个字符")
        String name
) {
}
