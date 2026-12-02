package io.github.schware.archive.document;

import java.time.Instant;
import java.util.List;

/**
 * 소유자에게 보여 주는 문서 (본문 포함).
 *
 * @param uuid      문서 UUID
 * @param scope     공개 범위 ({@code private}, {@code public})
 * @param title     제목
 * @param type      유형 (파일 표기)
 * @param summary   요약. 없으면 null
 * @param tags      Tag 목록
 * @param body      본문 Markdown (Front Matter 제외). 렌더링은 Next.js가 한다(ARC-09)
 * @param version   낙관적 버전 (STO-07). 수정할 때 그대로 돌려보낸다
 * @param createdAt 만든 시각 (UTC)
 * @param updatedAt 고친 시각 (UTC)
 * @param publicPath 공개 문서의 정식 공개 주소(예: {@code /p/notes-3f2a9c1b}, TKIK001-D016). 비공개거나 계산하지 않았으면 null
 */
public record DocumentView(String uuid, String scope, String title, String type, String summary, List<String> tags,
                           String body, long version, Instant createdAt, Instant updatedAt,
                           String publicPath) {

    static DocumentView of(Document d, String body) {
        return new DocumentView(d.getUuid(), d.getScope().fileValue(), d.getTitle(), d.getType().fileValue(),
                d.getSummary(), d.getKeywordList(), body, d.getVersion(), d.getCreatedAt(), d.getUpdatedAt(), null);
    }

    /**
     * @param path 공개 주소
     * @return 공개 주소를 넣은 사본
     */
    public DocumentView withPublicPath(String path) {
        return new DocumentView(uuid, scope, title, type, summary, tags, body, version, createdAt, updatedAt, path);
    }
}
