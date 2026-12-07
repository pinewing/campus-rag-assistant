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
    status      VARCHAR(16) DEFAULT 'pending',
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

-- 种子管理员账号（核心演示用；生产环境应改为初始化脚本并使用哈希密码）
-- MERGE 按 username 幂等：存在则更新，不存在则插入，避免脚本重复执行冲突
MERGE INTO t_user (username, password, role) KEY(username) VALUES ('admin', '123456', 'admin');

-- 演示学生账号（密码均为 123456，仅核心演示用）
MERGE INTO t_user (username, password, role) KEY(username) VALUES ('stu01', '123456', 'student');
MERGE INTO t_user (username, password, role) KEY(username) VALUES ('stu02', '123456', 'student');
MERGE INTO t_user (username, password, role) KEY(username) VALUES ('stu03', '123456', 'student');
