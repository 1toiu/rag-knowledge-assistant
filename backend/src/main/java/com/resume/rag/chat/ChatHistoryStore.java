package com.resume.rag.chat;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.List;

@Component
public class ChatHistoryStore {

    private final JdbcTemplate jdbcTemplate;

    public ChatHistoryStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void save(ChatHistoryRecord record) {
        jdbcTemplate.update(
                """
                        INSERT INTO chat_history (
                            id, user_id, question, answer, model, citation_count, created_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?)
                        """,
                record.id(),
                record.userId(),
                record.question(),
                record.answer(),
                record.model(),
                record.citationCount(),
                Timestamp.from(record.createdAt())
        );

        for (int index = 0; index < record.citations().size(); index++) {
            CitationResponse citation = record.citations().get(index);
            jdbcTemplate.update(
                    """
                            INSERT INTO chat_history_citations (
                                history_id, citation_order, document_id, chunk_id,
                                file_name, chunk_index, score, preview
                            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                            """,
                    record.id(),
                    index,
                    citation.documentId(),
                    citation.chunkId(),
                    citation.fileName(),
                    citation.chunkIndex(),
                    citation.score(),
                    citation.preview()
            );
        }
    }

    public List<ChatHistoryRecord> findRecentByUser(String userId, int limit) {
        return jdbcTemplate.query(
                """
                        SELECT id, user_id, question, answer, model, citation_count, created_at
                        FROM chat_history
                        WHERE user_id = ?
                        ORDER BY created_at DESC
                        LIMIT ?
                        """,
                (rs, rowNum) -> new ChatHistoryRecord(
                        rs.getString("id"),
                        rs.getString("user_id"),
                        rs.getString("question"),
                        rs.getString("answer"),
                        rs.getString("model"),
                        rs.getInt("citation_count"),
                        rs.getTimestamp("created_at").toInstant(),
                        findCitationsByHistoryId(rs.getString("id"))
                ),
                userId,
                Math.max(1, Math.min(limit, 50))
        );
    }

    private List<CitationResponse> findCitationsByHistoryId(String historyId) {
        return jdbcTemplate.query(
                """
                        SELECT document_id, chunk_id, file_name, chunk_index, score, preview
                        FROM chat_history_citations
                        WHERE history_id = ?
                        ORDER BY citation_order ASC
                        """,
                (rs, rowNum) -> new CitationResponse(
                        rs.getString("document_id"),
                        rs.getString("chunk_id"),
                        rs.getString("file_name"),
                        rs.getInt("chunk_index"),
                        rs.getInt("score"),
                        rs.getString("preview")
                ),
                historyId
        );
    }

    public int deleteByUser(String userId) {
        return jdbcTemplate.update("DELETE FROM chat_history WHERE user_id = ?", userId);
    }
}
