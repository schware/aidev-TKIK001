package io.github.schware.archive.document;

import io.github.schware.archive.common.value.FileValueEnum;

/**
 * 문서 유형 (DOC-04, DOC-08).
 *
 * <p>DB: {@code THOUGHT}, {@code DESIGN}, {@code DECISION}, {@code QUERY} /
 * 파일: {@code thought}, {@code design}, {@code decision}, {@code query}.
 * {@code query}는 쿼리 문서다. 쿼리는 본문의 {@code ```sql} 블록에 둔다(TKIK001-D017).
 */
public enum DocumentType implements FileValueEnum {
    THOUGHT("thought"),
    DESIGN("design"),
    DECISION("decision"),
    QUERY("query");

    private final String fileValue;

    DocumentType(String fileValue) {
        this.fileValue = fileValue;
    }

    @Override
    public String fileValue() {
        return fileValue;
    }

    /**
     * 파일 표기를 문서 유형으로 바꾼다.
     *
     * @param fileValue {@code thought}, {@code design}, {@code decision}, {@code query} 중 하나
     * @return 문서 유형
     * @throws io.github.schware.archive.common.value.InvalidFileValueException 그 밖의 값
     */
    public static DocumentType fromFileValue(String fileValue) {
        return FileValueEnum.fromFileValue(DocumentType.class, fileValue);
    }
}
