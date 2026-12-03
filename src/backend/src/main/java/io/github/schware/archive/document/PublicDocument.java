package io.github.schware.archive.document;

import java.time.Instant;
import java.util.List;

/**
 * 공개 문서 읽기 API의 응답 (AUTHZ-03, TKIK001-D016).
 *
 * <p>소유자 ID, 공개 범위, 파일 경로, 전체 UUID(겹칠 때 말고는)를 넣지 않는다(ARC-03).
 * 본문은 Markdown 원문이다. HTML로 바꾸고 정제하는 일은 Next.js가 한다(ARC-09).
 *
 * @param id        정식 id. UUID 앞 8자리, 겹치면 전체 UUID
 * @param slug      제목에서 만든 ASCII slug. 없으면 빈 문자열
 * @param path      정식 화면 주소. 예: {@code /p/ai-notes-3f2a9c1b}. 요청 주소와 다르면 화면이 301로 안내한다
 * @param title     제목
 * @param type      유형 코드
 * @param typeName  유형 표시 이름 (TKIK001-D033 결론 8)
 * @param summary   요약. 없으면 null
 * @param tags      Tag 목록
 * @param body      본문 Markdown (Front Matter 제외)
 * @param createdAt 만든 시각 (UTC)
 * @param updatedAt 고친 시각 (UTC)
 */
public record PublicDocument(String id, String slug, String path, String title, String type,
                             String typeName, String summary, List<String> tags, String body, Instant createdAt, Instant updatedAt) {
}
