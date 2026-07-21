CREATE TABLE IF NOT EXISTS documents (
    id VARCHAR(64) PRIMARY KEY,
    file_name VARCHAR(512) NOT NULL,
    extension VARCHAR(32) NOT NULL,
    size_bytes BIGINT NOT NULL,
    char_count INT NOT NULL,
    content LONGTEXT NOT NULL,
    uploaded_at TIMESTAMP(6) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS document_chunks (
    id VARCHAR(64) PRIMARY KEY,
    document_id VARCHAR(64) NOT NULL,
    chunk_index INT NOT NULL,
    start_offset INT NOT NULL,
    end_offset INT NOT NULL,
    char_count INT NOT NULL,
    content LONGTEXT NOT NULL,
    INDEX idx_document_chunks_document_id (document_id),
    INDEX idx_document_chunks_document_index (document_id, chunk_index),
    CONSTRAINT fk_document_chunks_document
        FOREIGN KEY (document_id)
        REFERENCES documents(id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS chat_history (
    id VARCHAR(64) PRIMARY KEY,
    question LONGTEXT NOT NULL,
    answer LONGTEXT NOT NULL,
    model VARCHAR(128) NOT NULL,
    citation_count INT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    INDEX idx_chat_history_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS chat_history_citations (
    history_id VARCHAR(64) NOT NULL,
    citation_order INT NOT NULL,
    document_id VARCHAR(64) NOT NULL,
    chunk_id VARCHAR(64) NOT NULL,
    file_name VARCHAR(512) NOT NULL,
    chunk_index INT NOT NULL,
    score INT NOT NULL,
    preview TEXT NOT NULL,
    PRIMARY KEY (history_id, citation_order),
    INDEX idx_chat_history_citations_history_id (history_id),
    CONSTRAINT fk_chat_history_citations_history
        FOREIGN KEY (history_id)
        REFERENCES chat_history(id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
