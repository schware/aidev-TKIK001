package io.github.schware.archive.document;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 문서 유형 공통코드의 한 행 (TKIK001-D033, 이전에는 enum이었다 — TKIK001-D017).
 *
 * <p>코드는 파일 Front Matter의 {@code type} 값과 DB {@code documents.type} 값이 같다(소문자, 변환 없음).
 * 코드는 만든 뒤 바꾸지 않는다. 지우지 않고 {@code use_yn}으로 사용 중지·되살리기를 한다.
 * 검사 규칙은 {@link DocumentRules#checkTypeCode}, {@link DocumentRules#checkTypeName}에 있다.
 */
@Entity
@Table(name = "document_types")
public class DocumentType {

    /** 코드가 {@code query}인 유형만 쿼리 전용 동작(테이블 이름 Tag 후보, .sql 불러오기)을 한다 (D033 결론 4) */
    public static final String QUERY = "query";

    @Id
    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "display_name", nullable = false, length = 50)
    private String displayName;

    @Column(name = "body_template", nullable = false, columnDefinition = "MEDIUMTEXT")
    private String bodyTemplate;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "use_yn", nullable = false, length = 1, columnDefinition = "CHAR(1)")
    private String useYn;

    /** JPA 전용 */
    protected DocumentType() {
    }

    /**
     * 새 유형을 만든다. 검사는 호출한 쪽({@link DocumentTypeService})이 먼저 한다.
     *
     * @param code         유형 코드
     * @param displayName  표시 이름
     * @param bodyTemplate 본문 틀. 없으면 빈 문자열
     * @param sortOrder    화면 순서
     * @param use          사용 여부
     */
    public DocumentType(String code, String displayName, String bodyTemplate, int sortOrder, boolean use) {
        this.code = code;
        this.displayName = displayName;
        this.bodyTemplate = bodyTemplate;
        this.sortOrder = sortOrder;
        this.useYn = use ? "Y" : "N";
    }

    /**
     * 코드 말고 모든 값을 바꾼다 (D033 결론 1: 코드는 바꾸지 않는다).
     *
     * @param displayName  표시 이름
     * @param bodyTemplate 본문 틀
     * @param sortOrder    화면 순서
     * @param use          사용 여부
     */
    public void change(String displayName, String bodyTemplate, int sortOrder, boolean use) {
        this.displayName = displayName;
        this.bodyTemplate = bodyTemplate;
        this.sortOrder = sortOrder;
        this.useYn = use ? "Y" : "N";
    }

    public String getCode() {
        return code;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getBodyTemplate() {
        return bodyTemplate;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    /**
     * @return {@code use_yn = 'Y'}이면 true (새 문서에서 고를 수 있다)
     */
    public boolean isInUse() {
        return "Y".equals(useYn);
    }
}
