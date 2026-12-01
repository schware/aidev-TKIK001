package io.github.schware.archive.document;

import io.github.schware.archive.common.value.FileValueEnum;

/**
 * 문서 유형 (DOC-04, DOC-08).
 *
 * <p>DB: {@code THOUGHT}, {@code DESIGN}, {@code DECISION} / 파일: {@code thought}, {@code design}, {@code decision}.
 */
public enum DocumentType implements FileValueEnum {
    THOUGHT("thought"),
    DESIGN("design"),
    DECISION("decision");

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
     * @param fileValue {@code thought}, {@code design}, {@code decision} 중 하나
     * @return 문서 유형
     * @throws io.github.schware.archive.common.value.InvalidFileValueException 그 밖의 값
     */
    public static DocumentType fromFileValue(String fileValue) {
        return FileValueEnum.fromFileValue(DocumentType.class, fileValue);
    }
}
