-- 校园 AI 助教（RAG）核心版 建表脚本（H2 / MySQL 通用）
-- 切换 MySQL 时见 schema/schema-mysql.sql

CREATE TABLE IF NOT EXISTS t_user (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    username   VARCHAR(64)  NOT NULL UNIQUE,
    password   VARCHAR(128) NOT NULL,
    role       VARCHAR(16)  NOT NULL DEFAULT 'student',
    created_at TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS t_doc (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    title       VARCHAR(255) NOT NULL,
    file_name   VARCHAR(255),
    upload_user VARCHAR(64),
    status      VARCHAR(16) DEFAULT 'ready',
    created_at  TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS t_chunk (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    doc_id      BIGINT      NOT NULL,
    chunk_index INT         NOT NULL,
    content     TEXT        NOT NULL,
    created_at  TIMESTAMP   DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS t_qa_record (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT,
    question   TEXT NOT NULL,
    answer     TEXT NOT NULL,
    sources    TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_chunk_doc ON t_chunk(doc_id);
