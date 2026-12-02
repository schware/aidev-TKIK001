package io.github.schware.archive.document;

import java.util.List;

/**
 * 문서 생성·수정 요청 (TKIK001-D017: 화면 폼 입력, YAML은 받지 않는다).
 *
 * <p>UUID, 소유자, 공개 범위, 시각 같은 서버 소유 값은 받지 않는다(DOC-03). JSON에 넣어도 무시된다.
 *
 * @param title   제목 (1~200자)
 * @param type    유형 ({@code thought}, {@code design}, {@code decision}, {@code query})
 * @param summary 요약 (최대 1,000자). 없으면 null
 * @param tags    Tag 목록 (최대 6개). 서버가 다듬는다(DOC-05)
 * @param body    본문 Markdown. 쿼리는 {@code ```sql} 블록에 둔다
 * @param version 수정할 때만: 마지막으로 읽은 버전 (STO-07). 생성할 때는 무시한다
 */
public record DocumentInput(String title, String type, String summary, List<String> tags, String body, Long version) {
}
