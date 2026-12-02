package io.github.schware.archive.document;

import io.github.schware.archive.common.value.InvalidFileValueException;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 사용자 검색어를 MySQL Full-text Boolean 검색식으로 바꾼다 (TKIK001-D025, SRCH-03).
 *
 * <ol>
 *   <li>앞뒤 공백을 지우고 공백으로 단어를 나눈다.</li>
 *   <li>단어 앞뒤의 Boolean 명령 글자({@code + - < > ( ) ~ * " @})를 지운다. 단어 안의 {@code - _ .}는 남긴다.</li>
 *   <li>2글자 미만 단어는 뺀다(ngram 2글자 단위라 찾지 못한다).</li>
 *   <li>남은 단어마다 {@code +"단어"}로 바꿔 이어 붙인다. 모든 단어가 들어간 문서만 찾는다.</li>
 * </ol>
 * 결과는 바인딩 변수로 쿼리에 넣는다. SQL 문장에 이어 붙이지 않는다.
 */
public final class SearchQuery {

    /** 검색어 최대 길이 (글자 수) */
    public static final int MAX_LENGTH = 100;
    /** 최대 단어 수 */
    public static final int MAX_TERMS = 5;
    /** 단어 최소 길이 (ngram_token_size) */
    public static final int MIN_TERM_LENGTH = 2;

    private static final Pattern EDGE_OPERATORS = Pattern.compile("^[+\\-<>()~*\"@]+|[+\\-<>()~*\"@]+$");
    private static final Pattern INNER_FORBIDDEN = Pattern.compile("[<>()~*\"@+]");

    private SearchQuery() {
    }

    /**
     * 검색어를 Boolean 검색식으로 바꾼다.
     *
     * @param raw 사용자 입력. null이나 공백뿐이면 검색하지 않는다는 뜻
     * @return 검색식(예: {@code +"ORDER_ITEM" +"튜닝"}). 검색하지 않으면 null
     * @throws InvalidFileValueException 100자 초과, 단어 5개 초과, 남는 단어가 없을 때 (400)
     */
    public static String toBooleanQuery(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String text = raw.strip();
        if (text.codePointCount(0, text.length()) > MAX_LENGTH) {
            throw new InvalidFileValueException("search query allows at most " + MAX_LENGTH + " characters");
        }
        String[] words = text.split("\\s+");
        if (words.length > MAX_TERMS) {
            throw new InvalidFileValueException("search query allows at most " + MAX_TERMS + " words");
        }
        List<String> terms = new ArrayList<>();
        for (String w : words) {
            String t = INNER_FORBIDDEN.matcher(EDGE_OPERATORS.matcher(w).replaceAll("")).replaceAll("");
            if (t.codePointCount(0, t.length()) >= MIN_TERM_LENGTH) {
                terms.add("+\"" + t + "\"");
            }
        }
        if (terms.isEmpty()) {
            throw new InvalidFileValueException("search words need at least " + MIN_TERM_LENGTH + " characters");
        }
        return String.join(" ", terms);
    }
}
