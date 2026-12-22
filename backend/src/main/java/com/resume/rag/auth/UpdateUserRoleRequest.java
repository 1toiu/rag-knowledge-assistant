package com.resume.rag.auth;

import jakarta.validation.constraints.NotBlank;

public record UpdateUserRoleRequest(
        @NotBlank(message = "角色编码不能为空")
        String role
) {
}
