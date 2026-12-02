package io.github.schware.archive.document;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 공개 문서 주소 {@code /p/{slug}-{id}}의 계산과 해석 (TKIK001-D016).
 *
 * <ul>
 *   <li>{@code id}: UUID 앞 8자리. 공개 문서끼리 겹치면 나중 문서는 전체 UUID를 쓴다.</li>
 *   <li>{@code slug}: 제목에서 영문 소문자·숫자만 남기고 나머지는 하이픈 하나로 바꾼다. 최대 {@value #SLUG_MAX_LENGTH}자.</li>
 * </ul>
 *
 * <p>상태가 없는 계산만 한다. DB 조회는 {@link PublicDocumentService}가 한다.
 */
public final class PublicDocumentKeys {

    /** slug 최대 길이 (TKIK001-D016 미해결 질문 3의 가정값) */
    public static final int SLUG_MAX_LENGTH = 60;
    /** 짧은 id 길이 */
    public static final int SHORT_ID_LENGTH = 8;
    /** 공개 문서 화면 주소 앞부분 (화면은 D5에서 만든다) */
    public static final String PAGE_PREFIX = "/p/";

    private static final Pattern SHORT_ID = Pattern.compile("[0-9a-f]{8}");
    private static final Pattern FULL_UUID =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    private PublicDocumentKeys() {
    }

    /**
     * 제목에서 ASCII slug를 만든다.
     *
     * @param title 문서 제목. null이면 빈 문자열로 본다
     * @return 영문 소문자·숫자·하이픈만 있는 slug. 남는 글자가 없으면 빈 문자열
     */
    public static String slugOf(String title) {
        if (title == null) {
            return "";
        }
        String lower = title.toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(lower.length());
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            boolean ascii = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
            if (ascii) {
                sb.append(c);
            } else if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '-') {
                sb.append('-');
            }
        }
        String slug = sb.length() > SLUG_MAX_LENGTH ? sb.substring(0, SLUG_MAX_LENGTH) : sb.toString();
        return stripTrailingHyphens(slug);
    }

    /**
     * UUID의 짧은 id(앞 8자리)를 돌려준다.
     *
     * @param uuid 문서 UUID (36자)
     * @return 앞 8자리
     */
    public static String shortIdOf(String uuid) {
        return uuid.substring(0, SHORT_ID_LENGTH);
    }

    /**
     * 화면 주소를 만든다.
     *
     * @param slug slug. 빈 문자열이면 id만 쓴다
     * @param id   짧은 id 또는 전체 UUID
     * @return {@code /p/{slug}-{id}} 또는 {@code /p/{id}}
     */
    public static String pagePath(String slug, String id) {
        return PAGE_PREFIX + (slug.isEmpty() ? id : slug + "-" + id);
    }

    /**
     * API에 들어온 id를 해석한다. 소문자 16진수 8자리나 소문자 UUID 36자만 받는다.
     *
     * @param id 요청 경로의 id
     * @return 해석 결과. 형식이 맞지 않으면 빈 값 (호출하는 쪽은 "없음"과 같은 404로 응답한다)
     */
    public static Optional<Key> parse(String id) {
        if (id == null) {
            return Optional.empty();
        }
        if (SHORT_ID.matcher(id).matches()) {
            return Optional.of(new Key(id, true));
        }
        if (FULL_UUID.matcher(id).matches()) {
            return Optional.of(new Key(id, false));
        }
        return Optional.empty();
    }

    private static String stripTrailingHyphens(String s) {
        int end = s.length();
        while (end > 0 && s.charAt(end - 1) == '-') {
            end--;
        }
        return s.substring(0, end);
    }

    /**
     * 해석한 id.
     *
     * @param value 짧은 id 또는 전체 UUID
     * @param shortId 짧은 id(8자리)이면 true
     */
    public record Key(String value, boolean shortId) {
    }
}
