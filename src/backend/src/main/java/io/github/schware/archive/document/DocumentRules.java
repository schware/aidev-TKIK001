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
    /** TKIK001-D033: 유형 코드 최대 길이 */
    public static final int MAX_TYPE_CODE = 30;
    /** TKIK001-D033: 유형 표시 이름 최대 길이 (글자 수) */
    public static final int MAX_TYPE_NAME = 50;
    /** TKIK001-D033: 유형 코드 모양. 영문 소문자로 시작, 영문 소문자·숫자·하이픈, 1~30자 */
    private static final java.util.regex.Pattern TYPE_CODE = java.util.regex.Pattern.compile("[a-z][a-z0-9-]{0,29}");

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

    /**
     * 유형 코드의 모양을 검사한다 (TKIK001-D033 결론 1). 표에 있는지는 보지 않는다.
     *
     * <p>파일 재파싱(Front Matter)·화면 입력·Re-index가 같은 규칙을 쓴다. 대문자, 공백, 한글은 거부한다.
     *
     * @param code 유형 코드
     * @throws InvalidFileValueException 모양이 틀렸을 때
     */
    public static void checkTypeCode(String code) {
        if (code == null || code.isEmpty()) {
            throw new InvalidFileValueException("type is required");
        }
        if (!TYPE_CODE.matcher(code).matches()) {
            // 값은 메시지에 넣지 않는다(파일 값이 log에 그대로 남지 않게).
            throw new InvalidFileValueException("type is not valid (lowercase letter first, then lowercase letters, "
                    + "digits or '-', at most " + MAX_TYPE_CODE + ")");
        }
    }

    /**
     * 유형 표시 이름을 검사한다 (TKIK001-D033 결론 1). 1~{@value #MAX_TYPE_NAME}자, 제어문자 거부.
     *
     * @param name 표시 이름 (앞뒤 공백을 지운 값)
     * @throws InvalidFileValueException 규칙에 맞지 않을 때
     */
    public static void checkTypeName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidFileValueException("display name is required");
        }
        if (name.codePointCount(0, name.length()) > MAX_TYPE_NAME) {
            throw new InvalidFileValueException("display name allows at most " + MAX_TYPE_NAME + " characters");
        }
        if (hasControl(name, false)) {
            throw new InvalidFileValueException("display name must not contain control characters");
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
