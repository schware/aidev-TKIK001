package io.github.schware.archive.document;

/** 없는 유형 코드. 404 {@code not_found}로 응답한다(TKIK001-D033). */
public class DocumentTypeNotFoundException extends RuntimeException {

    public DocumentTypeNotFoundException() {
        super("document type not found");
    }
}
