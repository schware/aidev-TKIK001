package io.github.schware.archive.document;

/**
 * 문서 유형 추가·수정 요청 (TKIK001-D033).
 *
 * @param code         유형 코드. 추가할 때만 쓰고, 수정할 때는 주소의 코드를 쓴다(코드는 바꾸지 않는다)
 * @param displayName  표시 이름 (1~50자)
 * @param bodyTemplate 본문 틀. 없으면 빈 틀
 * @param sortOrder    화면 순서 (0~9999). 추가할 때 없으면 맨 뒤
 * @param useYn        {@code Y} 또는 {@code N}. 추가할 때 없으면 {@code Y}
 */
public record DocumentTypeInput(String code, String displayName, String bodyTemplate, Integer sortOrder,
                                String useYn) {
}
