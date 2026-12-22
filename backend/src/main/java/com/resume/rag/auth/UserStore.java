package com.resume.rag.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class UserStore {

    private static final Logger log = LoggerFactory.getLogger(UserStore.class);

    private static final String USER_SELECT = """
            SELECT u.id, u.username, u.password_hash, u.enabled, u.created_at,
                   COALESCE(r.code, 'USER') AS role_code,
                   COALESCE(r.name, '普通用户') AS role_name
            FROM users u
            LEFT JOIN user_roles ur ON ur.user_id = u.id
            LEFT JOIN roles r ON r.id = ur.role_id
            """;

    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;

    public UserStore(JdbcTemplate jdbcTemplate, DataSource dataSource) {
        this.jdbcTemplate = jdbcTemplate;
        this.dataSource = dataSource;
    }

    public void ensureChatHistoryUserColumn() {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            if (!hasColumn(metaData, "chat_history", "user_id")) {
                jdbcTemplate.execute("ALTER TABLE chat_history ADD COLUMN user_id VARCHAR(64)");
                log.info("Added missing user_id column to chat_history table");
            }
        } catch (Exception ex) {
            log.warn("Could not verify chat_history.user_id column: {}", ex.getMessage());
        }
    }

    private boolean hasColumn(DatabaseMetaData metaData, String tableName, String columnName) throws Exception {
        for (String tableCandidate : new String[]{tableName, tableName.toUpperCase()}) {
            try (ResultSet rs = metaData.getColumns(null, null, tableCandidate, null)) {
                while (rs.next()) {
                    if (columnName.equalsIgnoreCase(rs.getString("COLUMN_NAME"))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public void ensureRole(String id, String code, String name) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM roles WHERE code = ?",
                Integer.class,
                code
        );
        if (count == null || count == 0) {
            jdbcTemplate.update(
                    "INSERT INTO roles (id, code, name) VALUES (?, ?, ?)",
                    id, code, name
            );
        }
    }

    public Optional<String> findRoleIdByCode(String code) {
        List<String> ids = jdbcTemplate.query(
                "SELECT id FROM roles WHERE code = ?",
                (rs, rowNum) -> rs.getString("id"),
                code
        );
        return ids.stream().findFirst();
    }

    public Optional<UserRecord> findByUsername(String username) {
        List<UserRecord> users = jdbcTemplate.query(
                USER_SELECT + " WHERE u.username = ?",
                (rs, rowNum) -> mapUser(rs),
                username
        );
        return users.stream().findFirst();
    }

    public Optional<UserRecord> findById(String id) {
        List<UserRecord> users = jdbcTemplate.query(
                USER_SELECT + " WHERE u.id = ?",
                (rs, rowNum) -> mapUser(rs),
                id
        );
        return users.stream().findFirst();
    }

    public List<AuthUser> findAll() {
        return jdbcTemplate.query(
                USER_SELECT + " ORDER BY u.created_at ASC, u.username ASC",
                (rs, rowNum) -> mapUser(rs).toAuthUser()
        );
    }

    @Transactional
    public AuthUser createUser(String username, String passwordHash, String roleCode) {
        String roleId = findRoleIdByCode(roleCode)
                .orElseThrow(() -> new IllegalArgumentException("不支持的角色类型：" + roleCode));
        String userId = UUID.randomUUID().toString();
        Instant now = Instant.now();

        jdbcTemplate.update(
                """
                        INSERT INTO users (id, username, password_hash, enabled, created_at)
                        VALUES (?, ?, ?, ?, ?)
                        """,
                userId,
                username,
                passwordHash,
                true,
                Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)",
                userId,
                roleId
        );

        return findById(userId)
                .map(UserRecord::toAuthUser)
                .orElseThrow(() -> new IllegalStateException("创建用户后读取失败。"));
    }

    public void updatePassword(String userId, String passwordHash) {
        jdbcTemplate.update(
                "UPDATE users SET password_hash = ? WHERE id = ?",
                passwordHash,
                userId
        );
    }

    @Transactional
    public AuthUser updateRole(String userId, String roleCode) {
        String roleId = findRoleIdByCode(roleCode)
                .orElseThrow(() -> new IllegalArgumentException("不支持的角色类型：" + roleCode));
        jdbcTemplate.update("DELETE FROM user_roles WHERE user_id = ?", userId);
        jdbcTemplate.update(
                "INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)",
                userId,
                roleId
        );
        return findById(userId)
                .map(UserRecord::toAuthUser)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在。"));
    }

    public AuthUser updateEnabled(String userId, boolean enabled) {
        jdbcTemplate.update(
                "UPDATE users SET enabled = ? WHERE id = ?",
                enabled,
                userId
        );
        return findById(userId)
                .map(UserRecord::toAuthUser)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在。"));
    }

    public int countEnabledAdmins() {
        Integer count = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM users u
                        JOIN user_roles ur ON ur.user_id = u.id
                        JOIN roles r ON r.id = ur.role_id
                        WHERE u.enabled = TRUE AND r.code = 'ADMIN'
                        """,
                Integer.class
        );
        return count == null ? 0 : count;
    }

    private static UserRecord mapUser(ResultSet rs) throws java.sql.SQLException {
        Timestamp createdAt = rs.getTimestamp("created_at");
        return new UserRecord(
                rs.getString("id"),
                rs.getString("username"),
                rs.getString("password_hash"),
                rs.getString("role_code"),
                rs.getString("role_name"),
                rs.getBoolean("enabled"),
                createdAt != null ? createdAt.toInstant() : Instant.now()
        );
    }
}
