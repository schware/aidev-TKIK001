package io.github.schware.archive.document;

import io.github.schware.archive.common.value.InvalidFileValueException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 파일↔DB 값 표기 변환 (DOC-08, Tech §2.4). */
class FileDbValueConversionTest {

    @Test
    void scopeMapsLowercaseFileValueToUppercaseDbValue() {
        assertThat(DocumentScope.fromFileValue("private")).isEqualTo(DocumentScope.PRIVATE);
        assertThat(DocumentScope.fromFileValue("public")).isEqualTo(DocumentScope.PUBLIC);
        assertThat(DocumentScope.PRIVATE.name()).isEqualTo("PRIVATE");
        assertThat(DocumentScope.PUBLIC.fileValue()).isEqualTo("public");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"team", "TEAM", "PUBLIC", "Public", " public", "public "})
    void scopeRejectsValuesOutsideTable(String value) {
        assertThatThrownBy(() -> DocumentScope.fromFileValue(value))
                .isInstanceOf(InvalidFileValueException.class);
    }

    @Test
    void typeRoundTripsForEveryValue() {
        for (DocumentType type : DocumentType.values()) {
            assertThat(DocumentType.fromFileValue(type.fileValue())).isEqualTo(type);
            assertThat(type.fileValue()).isEqualTo(type.name().toLowerCase());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"DECISION", "note", ""})
    void typeRejectsValuesOutsideTable(String value) {
        assertThatThrownBy(() -> DocumentType.fromFileValue(value))
                .isInstanceOf(InvalidFileValueException.class);
    }

    @Test
    void ownerIdConvertsBetweenStringAndLong() {
        assertThat(OwnerIds.fromFileValue("12345678")).isEqualTo(12345678L);
        assertThat(OwnerIds.toFileValue(12345678L)).isEqualTo("12345678");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"0", "-1", "+5", "012", "12a", " 12", "1.0", "99999999999999999999"})
    void ownerIdRejectsNonPositiveOrMalformedValues(String value) {
        assertThatThrownBy(() -> OwnerIds.fromFileValue(value))
                .isInstanceOf(InvalidFileValueException.class);
    }

    @Test
    void keywordsWrapWithCommasAndRoundTrip() {
        List<String> tags = List.of("markdown", "architecture", "생각-정리", "v2");
        String db = Keywords.toDbValue(tags);
        assertThat(db).isEqualTo(",markdown,architecture,생각-정리,v2,");
        assertThat(Keywords.fromDbValue(db)).containsExactlyElementsOf(tags);
    }

    @Test
    void keywordsEmptyMeansNull() {
        assertThat(Keywords.toDbValue(List.of())).isNull();
        assertThat(Keywords.toDbValue(null)).isNull();
        assertThat(Keywords.fromDbValue(null)).isEmpty();
        assertThat(Keywords.fromDbValue("")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Markdown", "a,b", "50%", "snake_case", "a/b", "has space", ""})
    void keywordsRejectInvalidTag(String tag) {
        assertThatThrownBy(() -> Keywords.toDbValue(List.of(tag)))
                .isInstanceOf(InvalidFileValueException.class);
    }

    @Test
    void keywordsRejectTooManyTooLongAndDuplicates() {
        assertThatThrownBy(() -> Keywords.toDbValue(List.of("a", "b", "c", "d", "e", "f", "g")))
                .isInstanceOf(InvalidFileValueException.class);
        assertThatThrownBy(() -> Keywords.toDbValue(List.of("a".repeat(51))))
                .isInstanceOf(InvalidFileValueException.class);
        assertThatThrownBy(() -> Keywords.toDbValue(List.of("a", "a")))
                .isInstanceOf(InvalidFileValueException.class);
        assertThatThrownBy(() -> Keywords.toDbValue(Arrays.asList("a", null)))
                .isInstanceOf(InvalidFileValueException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"markdown", ",markdown", "markdown,", ",", ",,", ",a,,b,"})
    void keywordsRejectBrokenDbValue(String dbValue) {
        assertThatThrownBy(() -> Keywords.fromDbValue(dbValue))
                .isInstanceOf(InvalidFileValueException.class);
    }
}
