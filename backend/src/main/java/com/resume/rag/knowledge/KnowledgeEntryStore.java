package com.resume.rag.knowledge;

import com.resume.rag.document.DocumentStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component
public class KnowledgeEntryStore {

    private static final int PREVIEW_LENGTH = 160;

    private static final String BASE_SELECT = """
            SELECT ke.id, ke.title, ke.content, ke.category_id, c.name AS category_name,
                   ke.author_id, u.username AS author_name, ke.document_id,
                   ke.created_at, ke.updated_at
            FROM knowledge_entries ke
            LEFT JOIN categories c ON c.id = ke.category_id
            LEFT JOIN users u ON u.id = ke.author_id
            """;

    private final JdbcTemplate jdbcTemplate;
    private final DocumentStore documentStore;

    public KnowledgeEntryStore(JdbcTemplate jdbcTemplate, DocumentStore documentStore) {
        this.jdbcTemplate = jdbcTemplate;
        this.documentStore = documentStore;
    }

    public List<KnowledgeEntryResponse> findAll(String keyword, String categoryId, String tagId) {
        StringBuilder sql = new StringBuilder(BASE_SELECT);
        List<Object> params = new ArrayList<>();
        List<String> conditions = new ArrayList<>();

        if (keyword != null && !keyword.isBlank()) {
            String pattern = "%" + keyword.trim().toLowerCase() + "%";
            conditions.add("(LOWER(ke.title) LIKE ? OR LOWER(ke.content) LIKE ?)");
            params.add(pattern);
            params.add(pattern);
        }
        if (categoryId != null && !categoryId.isBlank()) {
            conditions.add("ke.category_id = ?");
            params.add(categoryId.trim());
        }
        if (tagId != null && !tagId.isBlank()) {
            conditions.add("""
                    EXISTS (
                        SELECT 1 FROM knowledge_entry_tags ket
                        WHERE ket.entry_id = ke.id AND ket.tag_id = ?
                    )
                    """);
            params.add(tagId.trim());
        }

        if (!conditions.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", conditions));
        }
        sql.append(" ORDER BY ke.updated_at DESC, ke.created_at DESC");

        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> mapEntry(rs), params.toArray());
    }

    public Optional<KnowledgeEntryResponse> findById(String id) {
        List<KnowledgeEntryResponse> rows = jdbcTemplate.query(
                BASE_SELECT + " WHERE ke.id = ?",
                (rs, rowNum) -> mapEntry(rs),
                id
        );
        return rows.stream().findFirst();
    }

    public void insert(
            String id,
            String title,
            String content,
            String categoryId,
            String authorId,
            String documentId,
            Instant now
    ) {
        Timestamp timestamp = Timestamp.from(now);
        jdbcTemplate.update(
                """
                        INSERT INTO knowledge_entries (
                            id, title, content, category_id, author_id, document_id, created_at, updated_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                id,
                title,
                content,
                categoryId,
                authorId,
                documentId,
                timestamp,
                timestamp
        );
    }

    public void update(
            String id,
            String title,
            String content,
            String categoryId,
            String documentId,
            Instant updatedAt
    ) {
        jdbcTemplate.update(
                """
                        UPDATE knowledge_entries
                        SET title = ?, content = ?, category_id = ?, document_id = ?, updated_at = ?
                        WHERE id = ?
                        """,
                title,
                content,
                categoryId,
                documentId,
                Timestamp.from(updatedAt),
                id
        );
    }

    public void replaceTags(String entryId, List<String> tagIds) {
        jdbcTemplate.update("DELETE FROM knowledge_entry_tags WHERE entry_id = ?", entryId);
        for (String tagId : tagIds) {
            jdbcTemplate.update(
                    "INSERT INTO knowledge_entry_tags (entry_id, tag_id) VALUES (?, ?)",
                    entryId,
                    tagId
            );
        }
    }

    public boolean deleteById(String id) {
        return jdbcTemplate.update("DELETE FROM knowledge_entries WHERE id = ?", id) > 0;
    }

    public List<TagBrief> findTagsByEntryId(String entryId) {
        return jdbcTemplate.query(
                """
                        SELECT t.id, t.name
                        FROM tags t
                        JOIN knowledge_entry_tags ket ON ket.tag_id = t.id
                        WHERE ket.entry_id = ?
                        ORDER BY t.name ASC
                        """,
                (rs, rowNum) -> new TagBrief(rs.getString("id"), rs.getString("name")),
                entryId
        );
    }

    private KnowledgeEntryResponse mapEntry(ResultSet rs) throws SQLException {
        String id = rs.getString("id");
        String content = rs.getString("content");
        String documentId = rs.getString("document_id");
        Timestamp createdAt = rs.getTimestamp("created_at");
        Timestamp updatedAt = rs.getTimestamp("updated_at");
        return new KnowledgeEntryResponse(
                id,
                rs.getString("title"),
                content,
                previewOf(content),
                rs.getString("category_id"),
                rs.getString("category_name"),
                findTagsByEntryId(id),
                rs.getString("author_id"),
                rs.getString("author_name"),
                documentId,
                documentStore.countChunksByDocumentId(documentId),
                createdAt != null ? createdAt.toInstant() : Instant.now(),
                updatedAt != null ? updatedAt.toInstant() : Instant.now()
        );
    }

    private static String previewOf(String content) {
        if (content == null) {
            return "";
        }
        String normalized = content.replaceAll("\\s+", " ").trim();
        if (normalized.length() <= PREVIEW_LENGTH) {
            return normalized;
        }
        return normalized.substring(0, PREVIEW_LENGTH) + "...";
    }
}
