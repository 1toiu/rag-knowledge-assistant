package com.resume.rag.document;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Component
public class DocumentStore {

    private final JdbcTemplate jdbcTemplate;

    public DocumentStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void save(DocumentRecord document) {
        jdbcTemplate.update(
                """
                        INSERT INTO documents (
                            id, file_name, extension, size_bytes, char_count, content, uploaded_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?)
                        """,
                document.id(),
                document.fileName(),
                document.extension(),
                document.sizeBytes(),
                document.charCount(),
                document.content(),
                java.sql.Timestamp.from(document.uploadedAt())
        );

        for (DocumentChunk chunk : document.chunks()) {
            jdbcTemplate.update(
                    """
                            INSERT INTO document_chunks (
                                id, document_id, chunk_index, start_offset, end_offset, char_count, content
                            ) VALUES (?, ?, ?, ?, ?, ?, ?)
                            """,
                    chunk.id(),
                    chunk.documentId(),
                    chunk.index(),
                    chunk.startOffset(),
                    chunk.endOffset(),
                    chunk.charCount(),
                    chunk.content()
            );
        }
    }

    public Optional<DocumentRecord> findById(String id) {
        List<DocumentRecord> documents = jdbcTemplate.query(
                """
                        SELECT id, file_name, extension, size_bytes, char_count, content, uploaded_at
                        FROM documents
                        WHERE id = ?
                        """,
                (rs, rowNum) -> new DocumentRecord(
                        rs.getString("id"),
                        rs.getString("file_name"),
                        rs.getString("extension"),
                        rs.getLong("size_bytes"),
                        rs.getInt("char_count"),
                        rs.getString("content"),
                        findChunksByDocumentId(rs.getString("id")),
                        rs.getTimestamp("uploaded_at").toInstant()
                ),
                id
        );
        return documents.stream().findFirst();
    }

    public Collection<DocumentRecord> findAll() {
        return jdbcTemplate.query(
                """
                        SELECT id, file_name, extension, size_bytes, char_count, content, uploaded_at
                        FROM documents
                        ORDER BY uploaded_at DESC
                        """,
                (rs, rowNum) -> new DocumentRecord(
                        rs.getString("id"),
                        rs.getString("file_name"),
                        rs.getString("extension"),
                        rs.getLong("size_bytes"),
                        rs.getInt("char_count"),
                        rs.getString("content"),
                        findChunksByDocumentId(rs.getString("id")),
                        rs.getTimestamp("uploaded_at").toInstant()
                )
        );
    }

    public boolean existsByFileName(String fileName) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM documents WHERE LOWER(file_name) = LOWER(?)",
                Integer.class,
                fileName
        );
        return count != null && count > 0;
    }

    public List<DocumentChunk> findChunksByDocumentId(String documentId) {
        return jdbcTemplate.query(
                """
                        SELECT id, document_id, chunk_index, start_offset, end_offset, char_count, content
                        FROM document_chunks
                        WHERE document_id = ?
                        ORDER BY chunk_index ASC
                        """,
                (rs, rowNum) -> new DocumentChunk(
                        rs.getString("id"),
                        rs.getString("document_id"),
                        rs.getInt("chunk_index"),
                        rs.getInt("start_offset"),
                        rs.getInt("end_offset"),
                        rs.getInt("char_count"),
                        rs.getString("content")
                ),
                documentId
        );
    }

    @Transactional
    public boolean deleteById(String documentId) {
        int deleted = jdbcTemplate.update(
                "DELETE FROM documents WHERE id = ?",
                documentId
        );
        return deleted > 0;
    }
}
