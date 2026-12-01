-- V1: 사용자, 문서 검색 인덱스, 감사 이벤트 테이블
-- 기준: v0.9.1 Tech §2.1~§2.3 (DATA-01~04), 값 표기는 DB 대문자(DOC-08)
-- 모든 시각은 UTC로 저장한다(DOC-07).

CREATE TABLE users (
    github_id BIGINT NOT NULL PRIMARY KEY,
    login VARCHAR(100) NULL,
    role VARCHAR(16) NOT NULL DEFAULT 'ADMIN',
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT chk_users_role CHECK (role IN ('ADMIN')),
    CONSTRAINT chk_users_status CHECK (status IN ('ACTIVE', 'DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE documents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    uuid CHAR(36) NOT NULL UNIQUE,
    file_path VARCHAR(512) NOT NULL UNIQUE,
    owner_github_id BIGINT NOT NULL,
    scope VARCHAR(16) NOT NULL,
    title VARCHAR(255) NOT NULL,
    type VARCHAR(30) NOT NULL,
    summary TEXT,
    keywords VARCHAR(1000),
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT chk_documents_scope CHECK (scope IN ('PRIVATE', 'PUBLIC')),
    CONSTRAINT chk_documents_type CHECK (type IN ('THOUGHT', 'DESIGN', 'DECISION')),
    CONSTRAINT fk_documents_owner FOREIGN KEY (owner_github_id)
        REFERENCES users(github_id) ON DELETE RESTRICT,
    INDEX idx_owner_scope_updated (owner_github_id, scope, updated_at DESC),
    INDEX idx_scope_updated (scope, updated_at DESC),
    FULLTEXT INDEX idx_ft_search (title, summary, keywords) WITH PARSER ngram
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE audit_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_type VARCHAR(32) NOT NULL,
    actor_github_id BIGINT NULL,
    target_type VARCHAR(16) NOT NULL,
    target_id VARCHAR(64) NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    INDEX idx_audit_target_time (target_type, target_id, occurred_at),
    INDEX idx_audit_actor_time (actor_github_id, occurred_at),
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_github_id)
        REFERENCES users(github_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
