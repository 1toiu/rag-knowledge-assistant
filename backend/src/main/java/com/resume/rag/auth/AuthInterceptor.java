package com.resume.rag.auth;

import com.resume.rag.common.ForbiddenException;
import com.resume.rag.common.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthService authService;

    public AuthInterceptor(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            throw new UnauthorizedException("请先登录后再操作。");
        }

        String token = header.substring(BEARER_PREFIX.length()).trim();
        AuthUser user = authService.authenticateToken(token);
        AuthContext.setUser(request, user);

        if (requiresAdmin(request) && !user.isAdmin()) {
            throw new ForbiddenException("当前账号无权执行该操作，需要管理员权限。");
        }
        return true;
    }

    private static boolean requiresAdmin(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String method = request.getMethod();
        boolean isWriteMethod = "POST".equalsIgnoreCase(method)
                || "PUT".equalsIgnoreCase(method)
                || "DELETE".equalsIgnoreCase(method);

        if (uri.equals("/api/users") || uri.startsWith("/api/users/")) {
            return true;
        }
        if ("POST".equalsIgnoreCase(method) && uri.equals("/api/documents/upload")) {
            return true;
        }
        if ("DELETE".equalsIgnoreCase(method) && uri.startsWith("/api/documents/")) {
            return true;
        }
        if (isWriteMethod && (uri.equals("/api/categories") || uri.startsWith("/api/categories/"))) {
            return true;
        }
        if (isWriteMethod && (uri.equals("/api/tags") || uri.startsWith("/api/tags/"))) {
            return true;
        }
        return isWriteMethod && (uri.equals("/api/knowledge-entries") || uri.startsWith("/api/knowledge-entries/"));
    }
}
