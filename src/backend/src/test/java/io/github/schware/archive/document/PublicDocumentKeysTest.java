package io.github.schware.archive.document;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 공개 문서 주소 계산 (TKIK001-D016 결론 1~3). DB 없이 돈다. */
class PublicDocumentKeysTest {

    @Test
    void slugKeepsOnlyLowercaseAsciiLettersAndDigits() {
        assertThat(PublicDocumentKeys.slugOf("AI Thinking Notes v2")).isEqualTo("ai-thinking-notes-v2");
        assertThat(PublicDocumentKeys.slugOf("AI 생각 정리 v2")).isEqualTo("ai-v2");
        assertThat(PublicDocumentKeys.slugOf("  --SQL: tuning / JOIN!!  ")).isEqualTo("sql-tuning-join");
    }

    @Test
    void slugIsEmptyWhenNoAsciiRemains() {
        assertThat(PublicDocumentKeys.slugOf("생각 정리")).isEmpty();
        assertThat(PublicDocumentKeys.slugOf(null)).isEmpty();
        assertThat(PublicDocumentKeys.pagePath("", "3f2a9c1b")).isEqualTo("/p/3f2a9c1b");
    }

    @Test
    void slugIsCutToMaxLengthWithoutTrailingHyphen() {
        String title = "a".repeat(59) + " bbbb";
        String slug = PublicDocumentKeys.slugOf(title);
        assertThat(slug).hasSizeLessThanOrEqualTo(PublicDocumentKeys.SLUG_MAX_LENGTH).doesNotEndWith("-");
        assertThat(slug).isEqualTo("a".repeat(59));
    }

    @Test
    void parseAcceptsOnlyLowercaseShortIdOrFullUuid() {
        assertThat(PublicDocumentKeys.parse("3f2a9c1b")).hasValueSatisfying(k -> assertThat(k.shortId()).isTrue());
        assertThat(PublicDocumentKeys.parse("3f2a9c1b-0000-4000-8000-000000000001"))
                .hasValueSatisfying(k -> assertThat(k.shortId()).isFalse());
        assertThat(PublicDocumentKeys.parse("3F2A9C1B")).isEmpty();
        assertThat(PublicDocumentKeys.parse("3f2a9c1")).isEmpty();
        assertThat(PublicDocumentKeys.parse("3f2a%")).isEmpty();
        assertThat(PublicDocumentKeys.parse("ai-notes-3f2a9c1b")).isEmpty();
        assertThat(PublicDocumentKeys.parse("../3f2a9c1b")).isEmpty();
        assertThat(PublicDocumentKeys.parse(null)).isEmpty();
    }
}
