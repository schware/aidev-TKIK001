package io.github.schware.archive.document;

import io.github.schware.archive.common.value.InvalidFileValueException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Tag({@code keywords})의 파일↔DB 변환 (DOC-08, Tech §2.4, §3.2).
 *
 * <p>파일: YAML 목록 {@code [markdown, architecture]} / DB: 쉼표로 감싼 문자열 {@code ",markdown,architecture,"}.
 * 감싼 쉼표 덕분에 {@code LIKE '%,tag,%'}로 정확히 일치하는 Tag를 찾는다.
 *
 * <p>여기서는 이미 정규화된 Tag만 받고, 규칙에 맞지 않으면 거부한다. 입력을 정규화(소문자화, 공백→하이픈 등)하는
 * 일은 DOC-05 구현(D4)에서 저장 전에 한다.
 */
public final class Keywords {

    /** DOC-05: 최대 개수 */
    public static final int MAX_COUNT = 6;
    /** DOC-05: Tag 하나의 최대 길이 */
    public static final int MAX_LENGTH = 50;

    /** DOC-05: 한글 음절·영문 소문자·숫자·하이픈. 쉼표, %, _, / 등은 허용하지 않는다. */
    private static final Pattern TAG = Pattern.compile("[가-힣a-z0-9-]+");
    private static final String SEPARATOR = ",";

    private Keywords() {
    }

    /**
     * 파일의 Tag 목록을 DB 문자열로 바꾼다.
     *
     * @param tags 정규화된 Tag 목록. null 또는 빈 목록이면 Tag가 없다는 뜻이다.
     * @return {@code ",a,b,"} 형식 문자열. Tag가 없으면 null.
     * @throws InvalidFileValueException 개수·길이·문자·중복 규칙을 어길 때
     */
    public static String toDbValue(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return null;
        }
        validate(tags);
        return SEPARATOR + String.join(SEPARATOR, tags) + SEPARATOR;
    }

    /**
     * DB 문자열을 파일의 Tag 목록으로 바꾼다.
     *
     * @param dbValue {@code ",a,b,"} 형식 문자열. null 또는 빈 값이면 Tag가 없다는 뜻이다.
     * @return Tag 목록(저장 순서 유지). Tag가 없으면 빈 목록.
     * @throws InvalidFileValueException 형식이 깨졌거나 규칙을 어기는 값이 들어 있을 때
     */
    public static List<String> fromDbValue(String dbValue) {
        if (dbValue == null || dbValue.isEmpty()) {
            return List.of();
        }
        if (dbValue.length() < 3 || !dbValue.startsWith(SEPARATOR) || !dbValue.endsWith(SEPARATOR)) {
            throw new InvalidFileValueException("keywords db value must be wrapped with commas");
        }
        List<String> tags = List.of(dbValue.substring(1, dbValue.length() - 1).split(SEPARATOR, -1));
        validate(tags);
        return tags;
    }

    private static void validate(List<String> tags) {
        if (tags.size() > MAX_COUNT) {
            throw new InvalidFileValueException("keywords allow at most " + MAX_COUNT + " tags");
        }
        Set<String> seen = new HashSet<>();
        List<String> invalid = new ArrayList<>();
        for (String tag : tags) {
            if (tag == null || tag.isEmpty() || tag.length() > MAX_LENGTH || !TAG.matcher(tag).matches()) {
                invalid.add(String.valueOf(tag));
            } else if (!seen.add(tag)) {
                throw new InvalidFileValueException("keywords contain duplicate tag '" + tag + "'");
            }
        }
        if (!invalid.isEmpty()) {
            throw new InvalidFileValueException("keywords contain invalid tags " + invalid);
        }
    }
}
