package io.github.schware.archive.document;

/**
 * 문서 유형 한 줄 (소유자 API 응답, TKIK001-D033).
 *
 * @param code         유형 코드
 * @param displayName  표시 이름
 * @param bodyTemplate 본문 틀
 * @param sortOrder    화면 순서
 * @param useYn        {@code Y}(새 문서에서 고를 수 있음) 또는 {@code N}(사용 중지)
 */
public record DocumentTypeView(String code, String displayName, String bodyTemplate, int sortOrder, String useYn) {

    static DocumentTypeView of(DocumentType t) {
        return new DocumentTypeView(t.getCode(), t.getDisplayName(), t.getBodyTemplate(), t.getSortOrder(),
                t.isInUse() ? "Y" : "N");
    }
}
