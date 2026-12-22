package com.resume.rag.auth;

import com.resume.rag.common.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;

public final class AuthContext {

    public static final String ATTR_CURRENT_USER = "rag.currentUser";

    private AuthContext() {
    }

    public static void setUser(HttpServletRequest request, AuthUser user) {
        request.setAttribute(ATTR_CURRENT_USER, user);
    }

    public static AuthUser requireUser(HttpServletRequest request) {
        Object value = request.getAttribute(ATTR_CURRENT_USER);
        if (value instanceof AuthUser user) {
            return user;
        }
        throw new UnauthorizedException("请先登录后再操作。");
    }
}
