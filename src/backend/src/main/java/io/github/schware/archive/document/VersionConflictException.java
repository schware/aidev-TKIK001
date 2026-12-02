package io.github.schware.archive.document;

/** 수정 요청의 버전이 지금 버전과 다르다 (STO-07). 409로 응답한다. */
public class VersionConflictException extends RuntimeException {

    private final long currentVersion;

    /**
     * @param currentVersion 지금 DB의 버전
     */
    public VersionConflictException(long currentVersion) {
        super("document version conflict");
        this.currentVersion = currentVersion;
    }

    /**
     * @return 지금 DB의 버전
     */
    public long getCurrentVersion() {
        return currentVersion;
    }
}
