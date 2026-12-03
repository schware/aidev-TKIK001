package io.github.schware.archive.document;

import io.github.schware.archive.common.value.InvalidFileValueException;
import io.github.schware.archive.document.file.StorageException;
import io.github.schware.archive.query.SqlTablesController;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 문서 API의 오류 응답.
 *
 * <ul>
 *   <li>입력 규칙 위반 → 400 {@code {"error":"invalid_input","message":...}}. 메시지는 어떤 규칙인지 알려 준다</li>
 *   <li>없음·다른 소유자 → 404 {@code {"error":"not_found"}} (구별하지 않는다)</li>
 *   <li>없는 문서 유형 → 404 {@code {"error":"not_found"}} (TKIK001-D033)</li>
 *   <li>같은 코드의 유형이 이미 있음 → 409 {@code {"error":"type_exists"}} (TKIK001-D033)</li>
 *   <li>버전 충돌 → 409 {@code {"error":"version_conflict","currentVersion":n}}</li>
 *   <li>파일은 저장됐고 DB만 실패 → 500 {@code {"error":"index_dirty"}} (TKIK001-D026)</li>
 *   <li>되돌리기까지 실패 → 500 {@code {"error":"reconcile_required"}} (TKIK001-D026)</li>
 *   <li>파일 문제 → 500 {@code {"error":"storage_error"}}. 자세한 원인은 log에만 남긴다</li>
 * </ul>
 */
@RestControllerAdvice(basePackageClasses = {OwnerDocumentController.class, SqlTablesController.class})
public class DocumentApiErrors {

    private static final Logger log = LoggerFactory.getLogger(DocumentApiErrors.class);

    @ExceptionHandler(InvalidFileValueException.class)
    ResponseEntity<Map<String, Object>> invalid(InvalidFileValueException e) {
        log.info("document request rejected reason={}", e.getMessage());
        return body(HttpStatus.BAD_REQUEST, "invalid_input", "message", e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, Object>> unreadable(HttpMessageNotReadableException e) {
        return body(HttpStatus.BAD_REQUEST, "invalid_input", "message", "request body is not valid JSON");
    }

    @ExceptionHandler(DocumentNotFoundException.class)
    ResponseEntity<Map<String, Object>> notFound(DocumentNotFoundException e) {
        log.info("owner document not found");
        return body(HttpStatus.NOT_FOUND, "not_found", null, null);
    }

    @ExceptionHandler(DocumentTypeNotFoundException.class)
    ResponseEntity<Map<String, Object>> typeNotFound(DocumentTypeNotFoundException e) {
        log.info("document type not found");
        return body(HttpStatus.NOT_FOUND, "not_found", null, null);
    }

    @ExceptionHandler(DocumentTypeExistsException.class)
    ResponseEntity<Map<String, Object>> typeExists(DocumentTypeExistsException e) {
        log.info("document type already exists");
        return body(HttpStatus.CONFLICT, "type_exists", null, null);
    }

    @ExceptionHandler(VersionConflictException.class)
    ResponseEntity<Map<String, Object>> conflict(VersionConflictException e) {
        log.info("document version conflict currentVersion={}", e.getCurrentVersion());
        return body(HttpStatus.CONFLICT, "version_conflict", "currentVersion", e.getCurrentVersion());
    }

    @ExceptionHandler(IndexDirtyException.class)
    ResponseEntity<Map<String, Object>> indexDirty(IndexDirtyException e) {
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "index_dirty", null, null);
    }

    @ExceptionHandler(ReconcileRequiredException.class)
    ResponseEntity<Map<String, Object>> reconcile(ReconcileRequiredException e) {
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "reconcile_required", null, null);
    }

    @ExceptionHandler(StorageException.class)
    ResponseEntity<Map<String, Object>> storage(StorageException e) {
        log.error("document storage error reason={}", e.getMessage());
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "storage_error", null, null);
    }

    private static ResponseEntity<Map<String, Object>> body(HttpStatus status, String error, String key, Object value) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("error", error);
        if (key != null) {
            map.put(key, value);
        }
        return ResponseEntity.status(status).body(map);
    }
}
