package io.github.schware.archive.history;

/** git 명령을 실행하지 못했다(실행 파일 없음, 시간 초과 등). 메시지에 문서 제목·본문을 넣지 않는다. */
public class GitException extends RuntimeException {

    /**
     * @param message 원인
     */
    public GitException(String message) {
        super(message);
    }

    /**
     * @param message 원인
     * @param cause   원래 예외
     */
    public GitException(String message, Throwable cause) {
        super(message, cause);
    }
}
