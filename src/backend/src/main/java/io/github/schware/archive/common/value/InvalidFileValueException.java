package io.github.schware.archive.common.value;

/**
 * 파일(Front Matter) 값을 DB 값으로 바꿀 수 없을 때 던진다 (DOC-08).
 *
 * <p>Re-index 사전 검증과 저장 입력 검증에서 이 예외를 검증 실패로 다룬다(IDX-03).
 */
public class InvalidFileValueException extends IllegalArgumentException {

    /**
     * @param message 무엇이 왜 거부되었는지. 문서 본문이나 비밀값을 넣지 않는다.
     */
    public InvalidFileValueException(String message) {
        super(message);
    }
}
