package io.github.schware.archive.document;

/** 같은 코드의 유형이 이미 있다 (사용 중지 유형 포함). 409 {@code type_exists}로 응답한다(TKIK001-D033). */
public class DocumentTypeExistsException extends RuntimeException {

    public DocumentTypeExistsException() {
        super("document type already exists");
    }
}
