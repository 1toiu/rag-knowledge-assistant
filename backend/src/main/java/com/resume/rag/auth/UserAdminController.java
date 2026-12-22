package com.resume.rag.auth;

import com.resume.rag.common.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserAdminController {

    private final AuthService authService;

    public UserAdminController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public ApiResponse<List<AuthUser>> listUsers() {
        return ApiResponse.ok(authService.listUsers());
    }

    @PutMapping("/{userId}/role")
    public ApiResponse<AuthUser> updateRole(
            @PathVariable String userId,
            @Valid @RequestBody UpdateUserRoleRequest body,
            HttpServletRequest request
    ) {
        AuthUser operator = AuthContext.requireUser(request);
        return ApiResponse.ok(authService.updateUserRole(operator, userId, body.role()));
    }

    @PutMapping("/{userId}/status")
    public ApiResponse<AuthUser> updateStatus(
            @PathVariable String userId,
            @Valid @RequestBody UpdateUserStatusRequest body,
            HttpServletRequest request
    ) {
        AuthUser operator = AuthContext.requireUser(request);
        return ApiResponse.ok(authService.updateUserStatus(operator, userId, body.enabled()));
    }
}
