package com.resume.rag.auth;

import com.resume.rag.common.ForbiddenException;
import com.resume.rag.common.UnauthorizedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserStore userStore;
    private final PasswordHasher passwordHasher;
    private final TokenService tokenService;

    public AuthService(UserStore userStore, PasswordHasher passwordHasher, TokenService tokenService) {
        this.userStore = userStore;
        this.passwordHasher = passwordHasher;
        this.tokenService = tokenService;
    }

    public AuthResponse register(RegisterRequest request) {
        String username = request.username().trim();
        if (userStore.findByUsername(username).isPresent()) {
            throw new IllegalArgumentException("用户名已存在，请更换其他用户名。");
        }

        String passwordHash = passwordHasher.hash(request.password());
        AuthUser user = userStore.createUser(username, passwordHash, "USER");
        String token = tokenService.createToken(user);
        log.info("User registered: username={}, role={}", user.username(), user.role());
        return new AuthResponse(token, user);
    }

    public AuthResponse login(LoginRequest request) {
        String username = request.username().trim();
        UserRecord record = userStore.findByUsername(username)
                .orElseThrow(() -> new UnauthorizedException("用户名或密码错误。"));

        if (!passwordHasher.matches(request.password(), record.passwordHash())) {
            throw new UnauthorizedException("用户名或密码错误。");
        }
        if (!record.enabled()) {
            throw new ForbiddenException("该账号已被禁用，请联系管理员。");
        }

        AuthUser user = record.toAuthUser();
        String token = tokenService.createToken(user);
        log.info("User logged in: username={}, role={}", user.username(), user.role());
        return new AuthResponse(token, user);
    }

    public AuthUser authenticateToken(String token) {
        TokenService.TokenClaims claims = tokenService.verifyToken(token);
        UserRecord record = userStore.findById(claims.userId())
                .orElseThrow(() -> new UnauthorizedException("账号不存在或已失效，请重新登录。"));
        if (!record.enabled()) {
            throw new UnauthorizedException("该账号已被禁用，请重新联系管理员。");
        }
        return record.toAuthUser();
    }

    public void changePassword(AuthUser currentUser, ChangePasswordRequest request) {
        UserRecord record = userStore.findById(currentUser.id())
                .orElseThrow(() -> new UnauthorizedException("账号不存在，请重新登录。"));
        if (!passwordHasher.matches(request.oldPassword(), record.passwordHash())) {
            throw new IllegalArgumentException("原密码不正确。");
        }
        userStore.updatePassword(currentUser.id(), passwordHasher.hash(request.newPassword()));
        log.info("Password updated for user: {}", currentUser.username());
    }

    public List<AuthUser> listUsers() {
        return userStore.findAll();
    }

    public AuthUser updateUserRole(AuthUser operator, String targetUserId, String rawRoleCode) {
        String roleCode = rawRoleCode.trim().toUpperCase(Locale.ROOT);
        if (!"ADMIN".equals(roleCode) && !"USER".equals(roleCode)) {
            throw new IllegalArgumentException("角色仅支持 ADMIN 或 USER。");
        }

        UserRecord target = userStore.findById(targetUserId)
                .orElseThrow(() -> new IllegalArgumentException("目标用户不存在。"));

        if (operator.id().equals(target.id()) && !"ADMIN".equals(roleCode)) {
            throw new IllegalArgumentException("不能取消当前登录管理员自己的管理员角色。");
        }
        if ("ADMIN".equalsIgnoreCase(target.role()) && !"ADMIN".equals(roleCode)
                && target.enabled() && userStore.countEnabledAdmins() <= 1) {
            throw new IllegalArgumentException("系统至少需要保留一名可用管理员。");
        }

        AuthUser updated = userStore.updateRole(targetUserId, roleCode);
        log.info("Updated role: operator={}, target={}, newRole={}", operator.username(), updated.username(), updated.role());
        return updated;
    }

    public AuthUser updateUserStatus(AuthUser operator, String targetUserId, boolean enabled) {
        UserRecord target = userStore.findById(targetUserId)
                .orElseThrow(() -> new IllegalArgumentException("目标用户不存在。"));

        if (operator.id().equals(target.id()) && !enabled) {
            throw new IllegalArgumentException("不能禁用当前正在使用的管理员账号。");
        }
        if (!enabled && "ADMIN".equalsIgnoreCase(target.role())
                && target.enabled() && userStore.countEnabledAdmins() <= 1) {
            throw new IllegalArgumentException("系统至少需要保留一名可用管理员。");
        }

        AuthUser updated = userStore.updateEnabled(targetUserId, enabled);
        log.info("Updated status: operator={}, target={}, enabled={}", operator.username(), updated.username(), updated.enabled());
        return updated;
    }
}
