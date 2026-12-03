package io.github.schware.archive.document;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 문서 유형 공통코드 API (TKIK001-D033 결론 7).
 *
 * <p>{@code /api/**}라 로그인한 {@code ADMIN}(소유자)만 들어온다. GET이 아닌 요청은 CSRF 헤더가 필요하다(SEC-03).
 * 지우는 API는 없다. 사용 중지는 {@code useYn = N}으로 수정한다(결론 2). 로그인 없이 닿는 유형 목록은 없다.
 * 오류 응답은 {@link DocumentApiErrors}가 만든다.
 */
@RestController
@RequestMapping("/api/document-types")
public class DocumentTypeController {

    private final DocumentTypeService service;

    /**
     * @param service 유형 서비스
     */
    public DocumentTypeController(DocumentTypeService service) {
        this.service = service;
    }

    /**
     * 모든 유형 (사용 중지 포함).
     *
     * @return {@code sort_order}, {@code code} 순서
     */
    @GetMapping
    public List<DocumentTypeView> list() {
        return service.list();
    }

    /**
     * 유형을 추가한다.
     *
     * @param input 코드·표시 이름·본문 틀·순서·사용 여부
     * @return 201과 만든 유형. 같은 코드가 있으면 409
     */
    @PostMapping
    public ResponseEntity<DocumentTypeView> create(@RequestBody DocumentTypeInput input) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(input));
    }

    /**
     * 유형을 고친다. 코드는 바꾸지 않는다.
     *
     * @param code  유형 코드
     * @param input 표시 이름·본문 틀·순서·사용 여부
     * @return 고친 유형. 없는 코드면 404
     */
    @PutMapping("/{code}")
    public DocumentTypeView update(@PathVariable String code, @RequestBody DocumentTypeInput input) {
        return service.update(code, input);
    }
}
