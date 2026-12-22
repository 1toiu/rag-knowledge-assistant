package com.resume.rag.knowledge;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class TagStore {

    private final JdbcTemplate jdbcTemplate;

    public TagStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<TagResponse> findAllWithCount() {
        return jdbcTemplate.query(
                """
                        SELECT t.id, t.name, COUNT(ket.entry_id) AS entry_count
                        FROM tags t
                        LEFT JOIN knowledge_entry_tags ket ON ket.tag_id = t.id
                        GROUP BY t.id, t.name
                        ORDER BY t.name ASC
                        """,
                (rs, rowNum) -> new TagResponse(
                        rs.getString("id"),
                        rs.getString("name"),
                        rs.getInt("entry_count")
                )
        );
    }

    public Optional<TagResponse> findById(String id) {
        List<TagResponse> rows = jdbcTemplate.query(
                """
                        SELECT t.id, t.name, COUNT(ket.entry_id) AS entry_count
                        FROM tags t
                        LEFT JOIN knowledge_entry_tags ket ON ket.tag_id = t.id
                        WHERE t.id = ?
                        GROUP BY t.id, t.name
                        """,
                (rs, rowNum) -> new TagResponse(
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
                    "SELECT COUNT(*) FROM tags WHERE LOWER(name) = LOWER(?)",
                    Integer.class,
                    name
            );
        } else {
            count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM tags WHERE LOWER(name) = LOWER(?) AND id <> ?",
                    Integer.class,
                    name,
                    excludeId
            );
        }
        return count != null && count > 0;
    }

    public TagResponse create(String name) {
        String id = UUID.randomUUID().toString();
        jdbcTemplate.update("INSERT INTO tags (id, name) VALUES (?, ?)", id, name);
        return new TagResponse(id, name, 0);
    }

    public TagResponse update(String id, String name) {
        int updated = jdbcTemplate.update("UPDATE tags SET name = ? WHERE id = ?", name, id);
        if (updated == 0) {
            throw new IllegalArgumentException("标签不存在，无法修改。");
        }
        return findById(id).orElseThrow(() -> new IllegalArgumentException("标签不存在。"));
    }

    public boolean deleteById(String id) {
        return jdbcTemplate.update("DELETE FROM tags WHERE id = ?", id) > 0;
    }
}
