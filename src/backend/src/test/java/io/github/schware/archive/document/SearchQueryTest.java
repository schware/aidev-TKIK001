package io.github.schware.archive.document;

import io.github.schware.archive.common.value.InvalidFileValueException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 검색어 → Boolean 검색식 (TKIK001-D025). DB 없이 돈다. */
@Tag("security")
class SearchQueryTest {

    @Test
    void wordsBecomeRequiredPhrases() {
        assertThat(SearchQuery.toBooleanQuery("  ORDER_ITEM  튜닝 ")).isEqualTo("+\"ORDER_ITEM\" +\"튜닝\"");
        assertThat(SearchQuery.toBooleanQuery("sql-tuning dbo.Orders")).isEqualTo("+\"sql-tuning\" +\"dbo.Orders\"");
    }

    @Test
    void operatorsAreStripped() {
        assertThat(SearchQuery.toBooleanQuery("-tuning* +\"ORDER_ITEM\" (주문) ~x@y"))
                .isEqualTo("+\"tuning\" +\"ORDER_ITEM\" +\"주문\" +\"xy\"");
    }

    @Test
    void oneLetterWordsAreDroppedAndAllOneLetterIsRejected() {
        assertThat(SearchQuery.toBooleanQuery("a 튜닝")).isEqualTo("+\"튜닝\"");
        assertThatThrownBy(() -> SearchQuery.toBooleanQuery("a 뷰 *"))
                .isInstanceOf(InvalidFileValueException.class).hasMessageContaining("at least 2");
    }

    @Test
    void blankMeansNoSearch() {
        assertThat(SearchQuery.toBooleanQuery(null)).isNull();
        assertThat(SearchQuery.toBooleanQuery("   ")).isNull();
    }

    @Test
    void limits() {
        assertThatThrownBy(() -> SearchQuery.toBooleanQuery("가".repeat(101)))
                .isInstanceOf(InvalidFileValueException.class).hasMessageContaining("100");
        assertThatThrownBy(() -> SearchQuery.toBooleanQuery("aa bb cc dd ee ff"))
                .isInstanceOf(InvalidFileValueException.class).hasMessageContaining("5 words");
    }
}
