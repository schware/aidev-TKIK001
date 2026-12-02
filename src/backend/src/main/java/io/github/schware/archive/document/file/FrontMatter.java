package io.github.schware.archive.document.file;

import java.time.Instant;
import java.util.List;

/**
 * 문서 파일 맨 위의 Front Matter 값 (Master §6.2, DOC-03, DOC-08).
 *
 * <p>값은 파일 표기(소문자 enum, 문자열 owner_id)다. 검증은 {@link FrontMatterCodec}가 읽고 쓸 때 한다.
 *
 * @param uuid      문서 UUID (서버 소유)
 * @param title     제목
 * @param type      유형 ({@code thought}, {@code design}, {@code decision}, {@code query})
 * @param scope     공개 범위 ({@code private}, {@code public}) (서버 소유)
 * @param ownerId   소유자 GitHub 숫자 ID 문자열 (서버 소유)
 * @param summary   요약. 없으면 null
 * @param keywords  Tag 목록. 없으면 빈 목록
 * @param createdAt 만든 시각 UTC (서버 소유)
 * @param updatedAt 고친 시각 UTC
 */
public record FrontMatter(String uuid, String title, String type, String scope, String ownerId, String summary,
                          List<String> keywords, Instant createdAt, Instant updatedAt) {

    public FrontMatter {
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
    }
}
