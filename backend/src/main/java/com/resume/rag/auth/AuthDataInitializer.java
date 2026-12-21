package com.resume.rag.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AuthDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AuthDataInitializer.class);

    private final UserStore userStore;
    private final PasswordHasher passwordHasher;
    private final AuthProperties authProperties;

    public AuthDataInitializer(
            UserStore userStore,
            PasswordHasher passwordHasher,
            AuthProperties authProperties
    ) {
        this.userStore = userStore;
        this.passwordHasher = passwordHasher;
        this.authProperties = authProperties;
    }

    @Override
    public void run(ApplicationArguments args) {
        userStore.ensureChatHistoryUserColumn();
        userStore.ensureRole("role-admin", "ADMIN", "管理员");
        userStore.ensureRole("role-user", "USER", "普通用户");

        if (userStore.findByUsername("admin").isEmpty()) {
            userStore.createUser("admin", passwordHasher.hash(authProperties.effectiveAdminPassword()), "ADMIN");
            log.info("Initialized default admin user: admin");
        }
        if (userStore.findByUsername("user").isEmpty()) {
            userStore.createUser("user", passwordHasher.hash(authProperties.effectiveUserPassword()), "USER");
            log.info("Initialized default normal user: user");
        }
    }
}
