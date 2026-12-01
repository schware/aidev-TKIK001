package io.github.schware.archive.document;

import io.github.schware.archive.common.value.InvalidFileValueException;

import java.util.regex.Pattern;

/**
 * 문서 소유자 ID의 파일↔DB 변환 (DOC-08, Tech §2.4).
 *
 * <p>파일: {@code owner_id} 문자열(예: {@code "12345678"}) / DB: {@code owner_github_id} BIGINT.
 */
public final class OwnerIds {

    /** 앞에 0이 없는 양의 정수만 받는다. 부호, 공백, 소수점은 거부한다. */
    private static final Pattern GITHUB_ID = Pattern.compile("[1-9][0-9]{0,18}");

    private OwnerIds() {
    }

    /**
     * 파일의 {@code owner_id}를 DB 값으로 바꾼다.
     *
     * @param fileValue Front Matter의 {@code owner_id} 문자열
     * @return GitHub 숫자 ID
     * @throws InvalidFileValueException null, 빈 값, 숫자가 아닌 값, long 범위를 넘는 값
     */
    public static long fromFileValue(String fileValue) {
        if (fileValue == null || !GITHUB_ID.matcher(fileValue).matches()) {
            throw new InvalidFileValueException("owner_id must be a positive GitHub numeric id");
        }
        try {
            return Long.parseLong(fileValue);
        } catch (NumberFormatException e) {
            throw new InvalidFileValueException("owner_id is out of range");
        }
    }

    /**
     * DB의 소유자 ID를 파일 표기로 바꾼다.
     *
     * @param githubId GitHub 숫자 ID. 양수여야 한다.
     * @return {@code owner_id}에 쓸 문자열
     * @throws IllegalArgumentException 0 이하일 때
     */
    public static String toFileValue(long githubId) {
        if (githubId <= 0) {
            throw new IllegalArgumentException("githubId must be positive");
        }
        return Long.toString(githubId);
    }
}
