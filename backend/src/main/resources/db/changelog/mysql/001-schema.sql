--liquibase formatted sql

--changeset devsage:001-users
CREATE TABLE users (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    display_name  VARCHAR(100),
    role          VARCHAR(20)  NOT NULL,
    team          VARCHAR(50),
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP(6) NOT NULL,
    CONSTRAINT chk_users_role CHECK (role IN ('ADMIN', 'ENGINEER', 'VIEWER'))
);

--changeset devsage:001-documents
CREATE TABLE documents (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id              BIGINT        NOT NULL,
    title                 VARCHAR(255)  NOT NULL,
    filename              VARCHAR(255)  NOT NULL,
    content_type          VARCHAR(100),
    size_bytes            BIGINT        NOT NULL,
    sha256                CHAR(64)      NOT NULL,
    storage_path          VARCHAR(500)  NOT NULL,
    visibility            VARCHAR(20)   NOT NULL,
    team                  VARCHAR(50),
    status                VARCHAR(20)   NOT NULL,
    error_message         VARCHAR(1000),
    attempts              INT           NOT NULL DEFAULT 0,
    next_attempt_at       TIMESTAMP(6),
    processing_started_at TIMESTAMP(6),
    processed_at          TIMESTAMP(6),
    page_count            INT           NOT NULL DEFAULT 0,
    chunk_count           INT           NOT NULL DEFAULT 0,
    created_at            TIMESTAMP(6)  NOT NULL,
    updated_at            TIMESTAMP(6)  NOT NULL,
    CONSTRAINT fk_documents_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT uq_documents_owner_hash UNIQUE (owner_id, sha256),
    CONSTRAINT chk_documents_status CHECK (status IN ('PENDING', 'PROCESSING', 'READY', 'FAILED')),
    CONSTRAINT chk_documents_visibility CHECK (visibility IN ('ORGANIZATION', 'TEAM', 'PRIVATE'))
);
CREATE INDEX idx_documents_status ON documents (status, next_attempt_at);

--changeset devsage:001-conversations
CREATE TABLE conversations (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id   BIGINT       NOT NULL,
    title      VARCHAR(200) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_conversations_owner FOREIGN KEY (owner_id) REFERENCES users (id)
);
CREATE INDEX idx_conversations_owner ON conversations (owner_id, updated_at);

--changeset devsage:001-messages
CREATE TABLE messages (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    conversation_id BIGINT       NOT NULL,
    role            VARCHAR(20)  NOT NULL,
    content         MEDIUMTEXT   NOT NULL,
    grounded        BOOLEAN,
    follow_ups      TEXT,
    model           VARCHAR(100),
    latency_ms      BIGINT,
    created_at      TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_messages_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id) ON DELETE CASCADE,
    CONSTRAINT chk_messages_role CHECK (role IN ('USER', 'ASSISTANT'))
);
CREATE INDEX idx_messages_conversation ON messages (conversation_id, created_at);

--changeset devsage:001-message-sources
-- chunk_id points into the pgvector knowledge base (a different database), so it is not a foreign key.
CREATE TABLE message_sources (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    message_id    BIGINT       NOT NULL,
    citation_no   INT          NOT NULL,
    chunk_id      BIGINT       NOT NULL,
    source_type   VARCHAR(20)  NOT NULL,
    source_id     BIGINT       NOT NULL,
    title         VARCHAR(255) NOT NULL,
    page_number   INT,
    snippet       TEXT         NOT NULL,
    score         DOUBLE       NOT NULL,
    cited         BOOLEAN      NOT NULL,
    CONSTRAINT fk_sources_message FOREIGN KEY (message_id) REFERENCES messages (id) ON DELETE CASCADE
);
CREATE INDEX idx_sources_message ON message_sources (message_id);

--changeset devsage:001-feedback
CREATE TABLE feedback (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    message_id BIGINT        NOT NULL,
    user_id    BIGINT        NOT NULL,
    rating     INT           NOT NULL,
    reason     VARCHAR(30),
    comment    VARCHAR(2000),
    created_at TIMESTAMP(6)  NOT NULL,
    CONSTRAINT fk_feedback_message FOREIGN KEY (message_id) REFERENCES messages (id) ON DELETE CASCADE,
    CONSTRAINT fk_feedback_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT uq_feedback_message_user UNIQUE (message_id, user_id),
    CONSTRAINT chk_feedback_rating CHECK (rating IN (-1, 1))
);

--changeset devsage:001-incidents
CREATE TABLE incidents (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    title           VARCHAR(200) NOT NULL,
    service         VARCHAR(100) NOT NULL,
    severity        VARCHAR(10)  NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    error_message   TEXT,
    symptoms        TEXT,
    root_cause      TEXT,
    resolution      TEXT,
    visibility      VARCHAR(20)  NOT NULL,
    team            VARCHAR(50),
    created_by      BIGINT       NOT NULL,
    conversation_id BIGINT,
    indexed_at      TIMESTAMP(6),
    created_at      TIMESTAMP(6) NOT NULL,
    updated_at      TIMESTAMP(6) NOT NULL,
    resolved_at     TIMESTAMP(6),
    CONSTRAINT fk_incidents_creator FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_incidents_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id) ON DELETE SET NULL,
    CONSTRAINT chk_incidents_severity CHECK (severity IN ('SEV1', 'SEV2', 'SEV3', 'SEV4')),
    CONSTRAINT chk_incidents_status CHECK (status IN ('OPEN', 'INVESTIGATING', 'RESOLVED'))
);
CREATE INDEX idx_incidents_status ON incidents (status, created_at);

--changeset devsage:001-evaluations
CREATE TABLE eval_runs (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    started_by         BIGINT       NOT NULL,
    status             VARCHAR(20)  NOT NULL,
    case_count         INT          NOT NULL DEFAULT 0,
    retrieval_hit_rate DOUBLE,
    mrr                DOUBLE,
    citation_precision DOUBLE,
    keyword_coverage   DOUBLE,
    refusal_accuracy   DOUBLE,
    unsupported_rate   DOUBLE,
    pass_rate          DOUBLE,
    avg_latency_ms     DOUBLE,
    error_message      VARCHAR(1000),
    started_at         TIMESTAMP(6) NOT NULL,
    finished_at        TIMESTAMP(6),
    CONSTRAINT fk_eval_runs_user FOREIGN KEY (started_by) REFERENCES users (id)
);

CREATE TABLE eval_results (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    run_id             BIGINT       NOT NULL,
    case_id            VARCHAR(50)  NOT NULL,
    question           TEXT         NOT NULL,
    answerable         BOOLEAN      NOT NULL,
    retrieval_hit      BOOLEAN      NOT NULL,
    reciprocal_rank    DOUBLE       NOT NULL,
    citation_precision DOUBLE,
    keyword_coverage   DOUBLE,
    refused            BOOLEAN      NOT NULL,
    passed             BOOLEAN      NOT NULL,
    answer             MEDIUMTEXT,
    retrieved_titles   TEXT,
    latency_ms         BIGINT       NOT NULL,
    CONSTRAINT fk_eval_results_run FOREIGN KEY (run_id) REFERENCES eval_runs (id) ON DELETE CASCADE
);
