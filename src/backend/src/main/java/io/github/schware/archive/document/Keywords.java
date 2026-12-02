package io.github.schware.archive.document;

import io.github.schware.archive.common.value.InvalidFileValueException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Tag({@code keywords}) 규칙과 파일↔DB 변환 (DOC-05, DOC-08, Tech §2.4, §3.2, TKIK001-D017).
 *
 * <p>파일: YAML 목록 {@code [ORDER_ITEM, sql-tuning]} / DB: 쉼표로 감싼 문자열 {@code ",ORDER_ITEM,sql-tuning,"}.
 * 감싼 쉼표 덕분에 {@code LIKE '%,tag,%'}로 Tag 전체가 같은 문서를 찾는다. Tag에 {@code _}가 있으므로 LIKE에 넣을 때는
 * 반드시 {@link #likePattern(String)}으로 이스케이프한다.
 *
 * <p>규칙 (D017):
 * <ul>
 *   <li>최대 {@value #MAX_COUNT}개, 개당 {@value #MAX_LENGTH}자</li>
 *   <li>한글 음절, 영문 대소문자, 숫자, 하이픈 {@code -}, 밑줄 {@code _}, 점 {@code .}만. 대소문자는 입력 그대로 둔다</li>
 *   <li>{@code .}로 시작하거나 끝나는 Tag, {@code ..}가 든 Tag는 거부한다(주소에서 경로처럼 해석되지 않게)</li>
 *   <li>같은 Tag인지는 대소문자를 무시하고 본다</li>
 * </ul>
 */
public final class Keywords {

    /** DOC-05: 최대 개수 */
    public static final int MAX_COUNT = 6;
    /** DOC-05: Tag 하나의 최대 길이 */
    public static final int MAX_LENGTH = 50;

    private static final Pattern TAG = Pattern.compile("[가-힣A-Za-z0-9_.-]+");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Pattern HYPHENS = Pattern.compile("-{2,}");
    private static final String SEPARATOR = ",";

    private Keywords() {
    }

    /**
     * 사용자가 입력한 Tag를 규칙에 맞게 다듬고 검사한다 (DOC-05).
     *
     * <p>앞뒤 공백을 지우고, 안쪽 공백은 하이픈으로, 이어진 하이픈은 하나로 바꾼다. 빈 항목은 버린다.
     * 대소문자를 무시하고 같은 Tag가 또 나오면 먼저 나온 표기만 남긴다. 대소문자는 바꾸지 않는다.
     *
     * @param raw 입력 Tag 목록. null이면 빈 목록으로 본다
     * @return 다듬은 Tag 목록 (입력 순서 유지)
     * @throws InvalidFileValueException 다듬은 뒤 {@value #MAX_COUNT}개를 넘거나, 허용하지 않는 글자·길이일 때
     */
    public static List<String> normalize(List<String> raw) {
        if (raw == null) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String tag : raw) {
            if (tag == null) {
                continue;
            }
            String t = HYPHENS.matcher(SPACES.matcher(tag.strip()).replaceAll("-")).replaceAll("-");
            if (!t.isEmpty() && seen.add(t.toLowerCase(Locale.ROOT))) {
                out.add(t);
            }
        }
        validate(out);
        return List.copyOf(out);
    }

    /**
     * 파일의 Tag 목록을 DB 문자열로 바꾼다.
     *
     * @param tags 규칙에 맞는 Tag 목록. null 또는 빈 목록이면 Tag가 없다는 뜻이다.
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

    /**
     * Tag 하나가 규칙에 맞는지 본다. 개수·중복은 보지 않는다.
     *
     * @param tag Tag
     * @return 맞으면 true
     */
    public static boolean isValidTag(String tag) {
        return tag != null && !tag.isEmpty() && tag.length() <= MAX_LENGTH && TAG.matcher(tag).matches()
                && !tag.startsWith(".") && !tag.endsWith(".") && !tag.contains("..");
    }

    /**
     * Tag 하나와 정확히 일치하는 {@code keywords} LIKE 패턴을 만든다 (Tech §3.2, TKIK001-D017).
     *
     * <p>{@code \}, {@code %}, {@code _}를 {@code \}로 이스케이프한다. 쿼리에는 {@code ESCAPE '\\'}를 함께 쓴다.
     * 이스케이프하지 않으면 {@code ORDER_ITEM} 검색에 {@code ORDERXITEM}도 걸린다.
     *
     * @param tag 찾을 Tag
     * @return {@code %,<이스케이프한 tag>,%}
     */
    public static String likePattern(String tag) {
        String escaped = tag.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + SEPARATOR + escaped + SEPARATOR + "%";
    }

    private static void validate(List<String> tags) {
        if (tags.size() > MAX_COUNT) {
            throw new InvalidFileValueException("keywords allow at most " + MAX_COUNT + " tags");
        }
        Set<String> seen = new HashSet<>();
        List<String> invalid = new ArrayList<>();
        for (String tag : tags) {
            if (!isValidTag(tag)) {
                invalid.add(String.valueOf(tag));
            } else if (!seen.add(tag.toLowerCase(Locale.ROOT))) {
                throw new InvalidFileValueException("keywords contain duplicate tag '" + tag + "'");
            }
        }
        if (!invalid.isEmpty()) {
            throw new InvalidFileValueException("keywords contain invalid tags " + invalid);
        }
    }
}
