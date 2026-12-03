package io.github.schware.archive.document;

import java.time.Instant;
import java.util.List;

/**
 * Re-index 보고서 (IDX-05, IDX-06, OPS-07, TKIK001-D029). 경로·UUID·사유·개수만 담는다. 제목·본문은 넣지 않는다.
 *
 * @param status     {@code OK}(인덱스를 교체함) 또는 {@code FAILED}(검사 실패, 인덱스 그대로)
 * @param startedAt  시작 시각 (UTC)
 * @param finishedAt 끝난 시각 (UTC)
 * @param scanned    읽은 파일 수
 * @param added      새로 넣은 행 수
 * @param updated    값을 고친 행 수
 * @param removed    파일이 없어 지운 행 (D029)
 * @param errors     검사 실패 항목. 있으면 인덱스를 바꾸지 않았다
 * @param registeredTypes 유형 표에 없어 새로 등록한 유형 코드 (TKIK001-D033 결론 6). 오타 유형을 알아채는 데 쓴다
 */
public record ReindexReport(String status, Instant startedAt, Instant finishedAt, int scanned, int added, int updated,
                            List<Removed> removed, List<Problem> errors, List<String> registeredTypes) {

    static ReindexReport ok(Instant start, Instant end, int scanned, int added, int updated, List<Removed> removed,
                            List<String> registeredTypes) {
        return new ReindexReport("OK", start, end, scanned, added, updated, List.copyOf(removed), List.of(),
                List.copyOf(registeredTypes));
    }

    static ReindexReport failed(Instant start, Instant end, int scanned, List<Problem> errors) {
        return new ReindexReport("FAILED", start, end, scanned, 0, 0, List.of(), List.copyOf(errors), List.of());
    }

    /**
     * 검사 실패 항목.
     *
     * @param path   파일 상대 경로
     * @param uuid   UUID. 모르면 null
     * @param reason 사유 (규칙 이름)
     */
    public record Problem(String path, String uuid, String reason) {
    }

    /**
     * 파일이 없어 색인에서 지운 행. 파일을 되살리려면 Git 이력에서 이 경로를 찾는다(D027).
     *
     * @param uuid 문서 UUID
     * @param path 색인에 있던 경로
     */
    public record Removed(String uuid, String path) {
    }
}
