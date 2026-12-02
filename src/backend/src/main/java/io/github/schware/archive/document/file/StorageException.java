package io.github.schware.archive.document.file;

/**
 * 문서 파일을 읽거나 쓰지 못했다 (STO-01, SEC-05).
 *
 * <p>메시지에 문서 내용·제목을 넣지 않는다. API는 이 예외를 500(파일 시스템 문제)으로 응답한다.
 */
public class StorageException extends RuntimeException {

    /**
     * @param message 원인 (내용·제목 없이)
     */
    public StorageException(String message) {
        super(message);
    }

    /**
     * @param message 원인 (내용·제목 없이)
     * @param cause   원래 예외
     */
    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
