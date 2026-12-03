package io.github.schware.archive.document.file;

import io.github.schware.archive.common.value.InvalidFileValueException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Front Matter 읽기·쓰기 (T-15, T-17, DOC-03~07, TKIK001-D017, D019). DB 없이 돈다. */
@Tag("security")
class FrontMatterCodecTest {

    static final String UUID = "3f2a9c1b-0000-4000-8000-000000000001";
    static final Instant T = Instant.parse("2026-12-04T01:02:03Z");

    final FrontMatterCodec codec = new FrontMatterCodec();

    static FrontMatter fm(String title, List<String> tags) {
        return new FrontMatter(UUID, title, "query", "private", "1001", "요약\n둘째 줄", tags, T, T);
    }

    static String valid(String extraField) {
        return "---\n"
                + "uuid: \"" + UUID + "\"\n"
                + "title: \"t\"\n"
                + "type: \"thought\"\n"
                + "scope: \"private\"\n"
                + "owner_id: \"1001\"\n"
                + extraField
                + "created_at: \"2026-12-04T01:02:03Z\"\n"
                + "updated_at: \"2026-12-04T01:02:03Z\"\n"
                + "---\nbody\n";
    }

    @Test
    void t17_roundTripKeepsEveryValue() {
        FrontMatter in = fm("Query \"tuning\" \\ 생각 #1: a - b", List.of("ORDER_ITEM", "dbo.Orders", "no", "on"));
        String body = "# Query\n\n```sql\nSELECT * FROM ORDER_ITEM -- ---\n```\n---\n";
        String text = codec.write(in, body);

        FrontMatterCodec.Parsed back = codec.read(text);
        assertThat(back.frontMatter()).isEqualTo(in);
        assertThat(back.body()).isEqualTo(body);
        assertThat(text).startsWith("---\nuuid: \"" + UUID + "\"\ntitle: ");
    }

    @Test
    void d019_yaml11BooleansStayStrings() {
        String text = valid("keywords:\n  - no\n  - ON\n  - yes\n");
        assertThat(codec.read(text).frontMatter().keywords()).containsExactly("no", "ON", "yes");
    }

    @Test
    void t15_aliasIsRejected() {
        String text = valid("summary: &s \"x\"\nkeywords:\n  - *s\n");
        assertThatThrownBy(() -> codec.read(text)).isInstanceOf(InvalidFileValueException.class)
                .hasMessageContaining("alias");
    }

    @Test
    void t15_anchorAloneIsRejected() {
        String text = valid("summary: &s \"x\"\n");
        assertThatThrownBy(() -> codec.read(text)).isInstanceOf(InvalidFileValueException.class);
    }

    @Test
    void t15_billionLaughsIsRejected() {
        String text = valid("keywords: &a [\"x\", \"x\"]\nsummary: [*a, *a, *a]\n");
        assertThatThrownBy(() -> codec.read(text)).isInstanceOf(InvalidFileValueException.class);
    }

    @Test
    void t15_overOneMibIsRejected() {
        String big = valid("") + "x".repeat(1024 * 1024);
        assertThatThrownBy(() -> codec.read(big)).isInstanceOf(InvalidFileValueException.class)
                .hasMessageContaining("exceeds");
    }

    @Test
    void unknownDuplicateAndMissingFieldsAreRejected() {
        assertThatThrownBy(() -> codec.read(valid("role: \"ADMIN\"\n"))).isInstanceOf(InvalidFileValueException.class)
                .hasMessageContaining("unknown");
        assertThatThrownBy(() -> codec.read(valid("title: \"again\"\n"))).isInstanceOf(InvalidFileValueException.class);
        String missing = valid("").replace("owner_id: \"1001\"\n", "");
        assertThatThrownBy(() -> codec.read(missing)).isInstanceOf(InvalidFileValueException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void javaObjectTagsAreNotConstructed() {
        String text = valid("summary: !!javax.script.ScriptEngineManager [!!java.net.URLClassLoader [[!!java.net.URL [\"http://x\"]]]]\n");
        assertThatThrownBy(() -> codec.read(text)).isInstanceOf(InvalidFileValueException.class);
    }

    @Test
    void t17_invalidValuesAreRejectedOnReadToo() {
        // 유형은 공통코드라 표에 없는 코드(memo)도 모양만 맞으면 읽는다. 모양이 틀린 값은 거부한다(TKIK001-D033).
        assertThatThrownBy(() -> codec.read(valid("").replace("\"thought\"", "\"Memo\"")))
                .isInstanceOf(InvalidFileValueException.class);
        assertThat(codec.read(valid("").replace("\"thought\"", "\"memo\"")).frontMatter().type()).isEqualTo("memo");
        assertThatThrownBy(() -> codec.read(valid("").replace("2026-12-04T01:02:03Z\"\nupdated", "2026-12-04 10:02\"\nupdated")))
                .isInstanceOf(InvalidFileValueException.class);
        assertThatThrownBy(() -> codec.read(valid("").replace(UUID, UUID.toUpperCase())))
                .isInstanceOf(InvalidFileValueException.class);
        assertThatThrownBy(() -> codec.read(valid("keywords:\n  - \"a..b\"\n")))
                .isInstanceOf(InvalidFileValueException.class);
        assertThatThrownBy(() -> codec.read(valid("").replace("title: \"t\"", "title: \"" + "가".repeat(201) + "\"")))
                .isInstanceOf(InvalidFileValueException.class);
        assertThatThrownBy(() -> codec.read(valid("").replace("title: \"t\"", "title: \"a\\u0007b\"")))
                .isInstanceOf(InvalidFileValueException.class);
    }

    @Test
    void crlfFileIsReadAndBrokenDelimitersAreRejected() {
        assertThat(codec.read(valid("").replace("\n", "\r\n")).body()).isEqualTo("body\n");
        assertThatThrownBy(() -> codec.read("no front matter")).isInstanceOf(InvalidFileValueException.class);
        assertThatThrownBy(() -> codec.read("---\nuuid: \"x\"\n")).isInstanceOf(InvalidFileValueException.class);
    }

    @Test
    void writeRejectsInvalidValues() {
        assertThatThrownBy(() -> codec.write(fm("", List.of()), "")).isInstanceOf(InvalidFileValueException.class);
        assertThatThrownBy(() -> codec.write(fm("t", List.of("a", "b", "c", "d", "e", "f", "g")), ""))
                .isInstanceOf(InvalidFileValueException.class);
    }
}
