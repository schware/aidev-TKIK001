package io.github.schware.archive.document;

import io.github.schware.archive.common.value.FileValueEnum;

/**
 * 문서 공개 범위 (TKIK001-D005, DOC-08).
 *
 * <p>DB: {@code PRIVATE}, {@code PUBLIC} / 파일: {@code private}, {@code public}.
 * 기본값은 비공개다(ARC-05).
 */
public enum DocumentScope implements FileValueEnum {
    PRIVATE("private"),
    PUBLIC("public");

    private final String fileValue;

    DocumentScope(String fileValue) {
        this.fileValue = fileValue;
    }

    @Override
    public String fileValue() {
        return fileValue;
    }

    /**
     * 파일 표기를 공개 범위로 바꾼다.
     *
     * @param fileValue {@code private} 또는 {@code public}
     * @return 공개 범위
     * @throws io.github.schware.archive.common.value.InvalidFileValueException 그 밖의 값(옛 {@code team} 포함)
     */
    public static DocumentScope fromFileValue(String fileValue) {
        return FileValueEnum.fromFileValue(DocumentScope.class, fileValue);
    }
}
