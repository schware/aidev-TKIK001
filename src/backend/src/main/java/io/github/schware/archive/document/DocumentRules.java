package io.github.schware.archive.document;

import io.github.schware.archive.common.value.InvalidFileValueException;

/**
 * 문서 입력 규칙 (DOC-04, DOC-06).
 *
 * <p>화면 입력(DTO)과 파일 재파싱(Front Matter) 둘 다 이 규칙으로 검사한다(T-17).
 */
public final class DocumentRules {

    /** DOC-06: 파일 하나(Front Matter + 본문)의 최대 크기 */
    public static final int MAX_FILE_BYTES = 1024 * 1024;
    /** DOC-04: 제목 최대 길이 (글자 수) */
    public static final int MAX_TITLE = 200;
    /** DOC-04: 요약 최대 길이 (글자 수) */
    public static final int MAX_SUMMARY = 1000;

    private DocumentRules() {
    }

    /**
     * 제목을 검사한다. 1~{@value #MAX_TITLE}자, 앞뒤 공백만 있는 값과 제어문자를 거부한다.
     *
     * @param title 제목
     * @throws InvalidFileValueException 규칙에 맞지 않을 때
     */
    public static void checkTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new InvalidFileValueException("title is required");
        }
        if (title.codePointCount(0, title.length()) > MAX_TITLE) {
            throw new InvalidFileValueException("title allows at most " + MAX_TITLE + " characters");
        }
        if (hasControl(title, false)) {
            throw new InvalidFileValueException("title must not contain control characters");
        }
    }

    /**
     * 요약을 검사한다. 없어도 되고, 최대 {@value #MAX_SUMMARY}자. 줄바꿈만 허용하고 다른 제어문자는 거부한다.
     *
     * @param summary 요약. null 허용
     * @throws InvalidFileValueException 규칙에 맞지 않을 때
     */
    public static void checkSummary(String summary) {
        if (summary == null) {
            return;
        }
        if (summary.codePointCount(0, summary.length()) > MAX_SUMMARY) {
            throw new InvalidFileValueException("summary allows at most " + MAX_SUMMARY + " characters");
        }
        if (hasControl(summary, true)) {
            throw new InvalidFileValueException("summary must not contain control characters");
        }
    }

    private static boolean hasControl(String s, boolean allowNewline) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (allowNewline && c == '\n') {
                continue;
            }
            if (Character.isISOControl(c) || c == ' ' || c == ' ') {
                return true;
            }
        }
        return false;
    }
}
