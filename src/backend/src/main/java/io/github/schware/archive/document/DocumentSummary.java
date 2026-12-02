package io.github.schware.archive.document;

import java.time.Instant;
import java.util.List;

/**
 * 소유자 문서 목록의 한 줄 (본문 없음).
 *
 * @param uuid      문서 UUID
 * @param scope     공개 범위 ({@code private}, {@code public})
 * @param title     제목
 * @param type      유형 (파일 표기)
 * @param summary   요약. 없으면 null
 * @param tags      Tag 목록
 * @param version   낙관적 버전
 * @param updatedAt 고친 시각 (UTC)
 */
public record DocumentSummary(String uuid, String scope, String title, String type, String summary, List<String> tags,
                              long version, Instant updatedAt) {

    static DocumentSummary of(Document d) {
        return new DocumentSummary(d.getUuid(), d.getScope().fileValue(), d.getTitle(), d.getType().fileValue(),
                d.getSummary(), d.getKeywordList(), d.getVersion(), d.getUpdatedAt());
    }
}
