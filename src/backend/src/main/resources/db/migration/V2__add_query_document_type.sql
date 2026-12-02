-- V2: 문서 유형에 QUERY(쿼리 문서)를 더한다 (TKIK001-D017, DOC-04, DOC-08)
ALTER TABLE documents
    DROP CHECK chk_documents_type,
    ADD CONSTRAINT chk_documents_type CHECK (type IN ('THOUGHT', 'DESIGN', 'DECISION', 'QUERY'));
