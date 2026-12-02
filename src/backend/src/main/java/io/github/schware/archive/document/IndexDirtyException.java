package io.github.schware.archive.document;

/**
 * 파일은 저장됐는데 DB 인덱스 반영이 실패했다 ({@code INDEX_DIRTY}, STO-02, TKIK001-D026).
 *
 * <p>원본(파일)은 새 내용이다. 목록·검색만 옛 내용이며 Re-index(D9)로 고친다. API는 500
 * {@code {"error":"index_dirty"}}로 응답해 일반 저장 실패와 구분한다.
 */
public class IndexDirtyException extends RuntimeException {

    /**
     * @param cause DB 실패 원인
     */
    public IndexDirtyException(Throwable cause) {
        super("document file saved but index update failed", cause);
    }
}
