package io.github.schware.archive.document;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Tag별 문서 수를 센다 (Tag 모아보기, SRCH-02).
 *
 * <p>대소문자를 무시하고 같은 Tag로 센다(TKIK001-D017). 이름은 처음 본 표기를 쓴다.
 * 입력은 범위 조건을 건 쿼리 결과만 받는다({@link DocumentSearchRepository}).
 */
public final class TagCounts {

    private TagCounts() {
    }

    /**
     * @param keywordValues {@code keywords} DB 값 목록 ({@code ",a,b,"})
     * @return Tag별 문서 수. 많은 순, 같으면 이름순(대소문자 무시)
     */
    public static List<TagCount> count(List<String> keywordValues) {
        Map<String, TagCount> byKey = new LinkedHashMap<>();
        for (String value : keywordValues) {
            for (String tag : Keywords.fromDbValue(value)) {
                byKey.merge(tag.toLowerCase(Locale.ROOT), new TagCount(tag, 1),
                        (a, b) -> new TagCount(a.tag(), a.count() + 1));
            }
        }
        List<TagCount> out = new ArrayList<>(byKey.values());
        out.sort((a, b) -> a.count() != b.count()
                ? Long.compare(b.count(), a.count())
                : String.CASE_INSENSITIVE_ORDER.compare(a.tag(), b.tag()));
        return out;
    }

    /**
     * @param tag   Tag
     * @param count 그 Tag가 붙은 문서 수
     */
    public record TagCount(String tag, long count) {
    }
}
