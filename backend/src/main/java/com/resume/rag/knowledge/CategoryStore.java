package com.resume.rag.knowledge;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class CategoryStore {

    private final JdbcTemplate jdbcTemplate;

    public CategoryStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<CategoryResponse> findAllWithCount() {
        return jdbcTemplate.query(
                """
                        SELECT c.id, c.name, COUNT(ke.id) AS entry_count
                        FROM categories c
                        LEFT JOIN knowledge_entries ke ON ke.category_id = c.id
                        GROUP BY c.id, c.name
                        ORDER BY c.name ASC
                        """,
                (rs, rowNum) -> new CategoryResponse(
                        rs.getString("id"),
                        rs.getString("name"),
                        rs.getInt("entry_count")
                )
        );
    }

    public Optional<CategoryResponse> findById(String id) {
        List<CategoryResponse> rows = jdbcTemplate.query(
                """
                        SELECT c.id, c.name, COUNT(ke.id) AS entry_count
                        FROM categories c
                        LEFT JOIN knowledge_entries ke ON ke.category_id = c.id
                        WHERE c.id = ?
                        GROUP BY c.id, c.name
                        """,
                (rs, rowNum) -> new CategoryResponse(
                        rs.getString("id"),
                        rs.getString("name"),
                        rs.getInt("entry_count")
                ),
                id
        );
        return rows.stream().findFirst();
    }

    public boolean existsByNameIgnoreCase(String name, String excludeId) {
        Integer count;
        if (excludeId == null) {
            count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM categories WHERE LOWER(name) = LOWER(?)",
                    Integer.class,
                    name
            );
        } else {
            count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM categories WHERE LOWER(name) = LOWER(?) AND id <> ?",
                    Integer.class,
                    name,
                    excludeId
            );
        }
        return count != null && count > 0;
    }

    public CategoryResponse create(String name) {
        String id = UUID.randomUUID().toString();
        jdbcTemplate.update("INSERT INTO categories (id, name) VALUES (?, ?)", id, name);
        return new CategoryResponse(id, name, 0);
    }

    public CategoryResponse update(String id, String name) {
        int updated = jdbcTemplate.update("UPDATE categories SET name = ? WHERE id = ?", name, id);
        if (updated == 0) {
            throw new IllegalArgumentException("分类不存在，无法修改。");
        }
        return findById(id).orElseThrow(() -> new IllegalArgumentException("分类不存在。"));
    }

    public boolean deleteById(String id) {
        return jdbcTemplate.update("DELETE FROM categories WHERE id = ?", id) > 0;
    }
}
