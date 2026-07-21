CREATE TABLE IF NOT EXISTS documents (
    id VARCHAR(64) PRIMARY KEY,
    file_name VARCHAR(512) NOT NULL,
    extension VARCHAR(32) NOT NULL,
    size_bytes BIGINT NOT NULL,
    char_count INTEGER NOT NULL,
    content CLOB NOT NULL,
    uploaded_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS document_chunks (
    id VARCHAR(64) PRIMARY KEY,
    document_id VARCHAR(64) NOT NULL,
    chunk_index INTEGER NOT NULL,
    start_offset INTEGER NOT NULL,
    end_offset INTEGER NOT NULL,
    char_count INTEGER NOT NULL,
    content CLOB NOT NULL,
    CONSTRAINT fk_document_chunks_document
        FOREIGN KEY (document_id)
        REFERENCES documents(id)
        ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_document_chunks_document_id
    ON document_chunks(document_id);

CREATE INDEX IF NOT EXISTS idx_document_chunks_document_index
    ON document_chunks(document_id, chunk_index);

CREATE TABLE IF NOT EXISTS chat_history (
    id VARCHAR(64) PRIMARY KEY,
    question CLOB NOT NULL,
    answer CLOB NOT NULL,
    model VARCHAR(128) NOT NULL,
    citation_count INTEGER NOT NULL,
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_chat_history_created_at
    ON chat_history(created_at DESC);

CREATE TABLE IF NOT EXISTS chat_history_citations (
    history_id VARCHAR(64) NOT NULL,
    citation_order INTEGER NOT NULL,
    document_id VARCHAR(64) NOT NULL,
    chunk_id VARCHAR(64) NOT NULL,
    file_name VARCHAR(512) NOT NULL,
    chunk_index INTEGER NOT NULL,
    score INTEGER NOT NULL,
    preview CLOB NOT NULL,
    PRIMARY KEY (history_id, citation_order),
    CONSTRAINT fk_chat_history_citations_history
        FOREIGN KEY (history_id)
        REFERENCES chat_history(id)
        ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_chat_history_citations_history_id
    ON chat_history_citations(history_id);
