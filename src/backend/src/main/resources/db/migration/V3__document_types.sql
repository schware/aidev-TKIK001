-- V3: 문서 유형을 공통코드 표로 옮긴다 (TKIK001-D033, D017 결론 1·2 조정)
-- - 유형은 document_types에 두고, documents.type은 파일과 같은 소문자 코드로 FK를 건다(결론 5).
-- - 지우지 않고 use_yn으로 사용 중지한다(결론 2). 코드 모양은 앱(DocumentRules.checkTypeCode)과 이 CHECK가 함께 막는다.
-- - 코드 칸은 대소문자를 구분하는 utf8mb4_bin이다. FK 두 칸은 charset·collation이 같아야 한다(검토 R-5).
-- - MySQL DDL은 트랜잭션으로 묶이지 않는다. 중간에 실패하면 반쯤 바뀐 상태가 남으니 dell에서 먼저 확인한다(검토 R-6).

CREATE TABLE document_types (
    code VARCHAR(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL PRIMARY KEY,
    display_name VARCHAR(50) NOT NULL,
    body_template MEDIUMTEXT NOT NULL,
    sort_order INT NOT NULL,
    use_yn CHAR(1) NOT NULL DEFAULT 'Y',
    CONSTRAINT chk_document_types_code CHECK (REGEXP_LIKE(code, '^[a-z][a-z0-9-]{0,29}$', 'c')),
    CONSTRAINT chk_document_types_use_yn CHECK (use_yn IN ('Y', 'N')),
    CONSTRAINT chk_document_types_sort_order CHECK (sort_order BETWEEN 0 AND 9999)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 기본 4개: 이전 화면 값(src/frontend/src/lib/documents.ts의 TYPE_LABELS, BODY_TEMPLATES) 그대로
INSERT INTO document_types (code, display_name, body_template, sort_order, use_yn) VALUES
    ('thought', '생각', '', 10, 'Y'),
    ('design', '설계', '', 20, 'Y'),
    ('decision', '결정', '', 30, 'Y'),
    ('query', '쿼리', CONCAT('# Summary', CHAR(10), CHAR(10), CHAR(10), CHAR(10), '# Query', CHAR(10), CHAR(10),
                            '```sql', CHAR(10), CHAR(10), '```', CHAR(10)), 40, 'Y');

ALTER TABLE documents DROP CHECK chk_documents_type;

UPDATE documents SET type = LOWER(type);

ALTER TABLE documents
    MODIFY type VARCHAR(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    ADD CONSTRAINT fk_documents_type FOREIGN KEY (type) REFERENCES document_types (code)
        ON DELETE RESTRICT ON UPDATE RESTRICT;
