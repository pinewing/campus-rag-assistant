-- 校园 AI 助教（RAG）核心版 建表脚本（H2 / MySQL 通用）
-- 切换 MySQL 时见 schema/schema-mysql.sql

CREATE TABLE IF NOT EXISTS t_user (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    username   VARCHAR(64)  NOT NULL UNIQUE,
    password   VARCHAR(128) NOT NULL,
    role       VARCHAR(16)  NOT NULL DEFAULT 'student',
    created_at TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
);

-- 账号启用状态：1 启用 / 0 停用（管理端可停用而不用删除）
ALTER TABLE t_user ADD COLUMN IF NOT EXISTS enabled INT DEFAULT 1;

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
    section     VARCHAR(255),
    line_start  INT,
    line_end    INT,
    created_at  TIMESTAMP   DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS t_qa_record (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT,
    question   TEXT NOT NULL,
    answer     TEXT NOT NULL,
    sources    TEXT,
    rating     INT DEFAULT 0,
    feedback   VARCHAR(500),
    handoff    INT DEFAULT 0,
    handoff_reason VARCHAR(200),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 人工抽检：每周抽查对话，记录准确/不准确
CREATE TABLE IF NOT EXISTS t_review_sample (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    qa_id      BIGINT NOT NULL,
    reviewer   VARCHAR(64),
    verdict    VARCHAR(16) NOT NULL,
    note       VARCHAR(300),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_chunk_doc ON t_chunk(doc_id);

-- 题库（学生练习 / 教师组卷共用）
CREATE TABLE IF NOT EXISTS t_question (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    subject    VARCHAR(64),
    knowledge  VARCHAR(128),
    difficulty VARCHAR(16) DEFAULT 'easy',
    type       VARCHAR(16) NOT NULL,
    stem       TEXT NOT NULL,
    options    TEXT,
    answer     TEXT NOT NULL,
    analysis   TEXT,
    keywords   VARCHAR(255)
);

-- 试卷（自动组卷结果）
CREATE TABLE IF NOT EXISTS t_paper (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    title        VARCHAR(255) NOT NULL,
    subject      VARCHAR(64),
    total_score  INT DEFAULT 100,
    question_ids VARCHAR(1000),
    created_by   VARCHAR(64),
    created_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 作答记录（自动批改结果）
CREATE TABLE IF NOT EXISTS t_submission (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    paper_id    BIGINT,
    user_id     BIGINT,
    answers     TEXT,
    score       INT DEFAULT 0,
    detail      TEXT,
    need_manual INT DEFAULT 0,
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 校园服务问答（招生、入学、制度、报销、挂失、网络等）
CREATE TABLE IF NOT EXISTS t_campus_faq (
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    category VARCHAR(64),
    question VARCHAR(255),
    answer   TEXT,
    keywords VARCHAR(255)
);

-- 办事工单（进度查询）
CREATE TABLE IF NOT EXISTS t_ticket (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT,
    category   VARCHAR(64),
    content    TEXT,
    status     VARCHAR(16) DEFAULT 'submitted',
    reply      TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 文献库（示例数据，用于检索与引文格式演示）
CREATE TABLE IF NOT EXISTS t_reference_doc (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    title         VARCHAR(255),
    authors       VARCHAR(255),
    pub_year      INT,
    source        VARCHAR(255),
    kind          VARCHAR(32),
    abstract_text TEXT,
    keywords      VARCHAR(255)
);

-- 种子管理员账号（核心演示用；生产环境应改为初始化脚本并使用哈希密码）
-- MERGE 按 username 幂等：存在则更新，不存在则插入，避免脚本重复执行冲突
MERGE INTO t_user (username, password, role) KEY(username) VALUES ('admin', '123456', 'admin');

-- 演示学生账号（密码均为 123456，仅核心演示用）
MERGE INTO t_user (username, password, role) KEY(username) VALUES ('stu01', '123456', 'student');
MERGE INTO t_user (username, password, role) KEY(username) VALUES ('stu02', '123456', 'student');
MERGE INTO t_user (username, password, role) KEY(username) VALUES ('stu03', '123456', 'student');

-- 演示教师账号
MERGE INTO t_user (username, password, role) KEY(username) VALUES ('tea01', '123456', 'teacher');
