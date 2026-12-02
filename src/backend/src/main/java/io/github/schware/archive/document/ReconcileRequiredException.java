package io.github.schware.archive.document;

/**
 * 보관·공개 범위 변경이 실패했고 되돌리기도 실패했다 ({@code RECONCILE_REQUIRED}, STO-04, STO-05, TKIK001-D026).
 *
 * <p>파일 위치와 DB 인덱스가 어긋나 있을 수 있다. 사람이 log의 경로를 보고 맞추거나 Re-index(D9)로 고친다.
 * API는 500 {@code {"error":"reconcile_required"}}로 응답한다.
 */
public class ReconcileRequiredException extends RuntimeException {

    /**
     * @param cause 처음 실패 원인
     */
    public ReconcileRequiredException(Throwable cause) {
        super("document operation failed and rollback failed", cause);
    }
}
