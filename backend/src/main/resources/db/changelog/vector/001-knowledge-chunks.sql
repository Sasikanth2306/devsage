--liquibase formatted sql

--changeset devsage:001-pgvector
CREATE EXTENSION IF NOT EXISTS vector;

--changeset devsage:001-document-chunks
-- One row per chunk of a knowledge source (an uploaded document or an incident record).
-- Access columns are copied from the source so authorization is enforced inside the retrieval query.
CREATE TABLE document_chunks (
    id           BIGSERIAL PRIMARY KEY,
    source_type  VARCHAR(20)  NOT NULL,
    source_id    BIGINT       NOT NULL,
    chunk_index  INT          NOT NULL,
    title        TEXT         NOT NULL,
    page_number  INT,
    content      TEXT         NOT NULL,
    embedding    vector(${embedding_dimensions}) NOT NULL,
    content_tsv  tsvector GENERATED ALWAYS AS (
                     setweight(to_tsvector('english', coalesce(title, '')), 'A') ||
                     setweight(to_tsvector('english', content), 'B')) STORED,
    owner_id     BIGINT       NOT NULL,
    team         VARCHAR(50),
    visibility   VARCHAR(20)  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_chunks_source UNIQUE (source_type, source_id, chunk_index)
);
CREATE INDEX idx_chunks_embedding ON document_chunks USING hnsw (embedding vector_cosine_ops);
CREATE INDEX idx_chunks_tsv ON document_chunks USING gin (content_tsv);
CREATE INDEX idx_chunks_access ON document_chunks (visibility, team, owner_id);
