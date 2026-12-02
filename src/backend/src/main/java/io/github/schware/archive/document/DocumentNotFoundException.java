package io.github.schware.archive.document;

/** 문서가 없거나 요청한 사람이 볼 수 없다. 두 경우를 구별하지 않고 404로 응답한다(AUTHZ-02, AUTHZ-03). */
public class DocumentNotFoundException extends RuntimeException {

    public DocumentNotFoundException() {
        super("document not found");
    }
}
