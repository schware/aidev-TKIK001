package io.github.schware.archive.document;

import java.time.Instant;
import java.util.List;

/**
 * 공개 문서 목록의 한 줄 (비로그인, TKIK001-D024). 본문, 소유자, 공개 범위, 파일 경로는 넣지 않는다(T-10).
 *
 * @param id        정식 id (TKIK001-D016)
 * @param path      정식 화면 주소 {@code /p/{slug}-{id}}
 * @param title     제목
 * @param type      유형 코드
 * @param typeName  유형 표시 이름 (TKIK001-D033 결론 8)
 * @param summary   요약. 없으면 null
 * @param tags      Tag 목록
 * @param createdAt 만든 시각 (UTC)
 * @param updatedAt 고친 시각 (UTC)
 */
public record PublicListItem(String id, String path, String title, String type, String typeName, String summary,
                             List<String> tags,
                             Instant createdAt, Instant updatedAt) {
}
