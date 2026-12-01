package io.github.schware.archive.audit;

/** 감사 이벤트 종류 (DATA-03, Tech §2.3). 가입·승인·팀 공유 이벤트는 삭제되었다(TKIK001-D005, D006). */
public enum AuditEventType {
    DOCUMENT_CREATED,
    DOCUMENT_UPDATED,
    DOCUMENT_PUBLISHED,
    DOCUMENT_UNPUBLISHED,
    DOCUMENT_ARCHIVED
}
