package io.github.schware.archive.document;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 로그인한 소유자의 문서 API (AUTHZ-01, AUTHZ-02, ARC-04, STO-01, STO-05).
 *
 * <p>이 경로는 {@code SecurityConfig}가 로그인한 {@code ADMIN}만 들여보내고, {@code AccountStatusFilter}가
 * {@code ACTIVE}인지 다시 본다. GET이 아닌 요청은 CSRF 헤더가 필요하다(SEC-03). {@link DocumentService}는
 * 소유자 조건을 DB 조회에 건다. UUID를 안다고 다른 소유자의 문서를 보거나 바꾸지 못한다(404).
 *
 * <p>오류 응답은 {@link DocumentApiErrors}가 만든다. 목록은 D5~D6에서 더한다.
 */
@RestController
@RequestMapping("/api/documents")
public class OwnerDocumentController {

    private final DocumentService service;

    /**
     * @param service 문서 서비스
     */
    public OwnerDocumentController(DocumentService service) {
        this.service = service;
    }

    /**
     * 문서를 만든다. 공개 범위는 항상 비공개다(ARC-05).
     *
     * @param input          제목·유형·요약·Tag·본문
     * @param authentication 현재 로그인 (이름은 GitHub 숫자 ID)
     * @return 201과 만든 문서
     */
    @PostMapping
    public ResponseEntity<DocumentView> create(@RequestBody DocumentInput input, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(ownerId(authentication), input));
    }

    /**
     * 소유자 문서 하나를 본문과 함께 돌려준다. 공개·비공개 모두.
     *
     * @param uuid           문서 UUID
     * @param authentication 현재 로그인
     * @return 200과 문서. 없거나 다른 소유자의 문서면 404
     */
    @GetMapping("/{uuid}")
    public DocumentView get(@PathVariable String uuid, Authentication authentication) {
        return service.read(ownerId(authentication), uuid);
    }

    /**
     * 문서를 고친다.
     *
     * @param uuid           문서 UUID
     * @param input          제목·유형·요약·Tag·본문·마지막으로 읽은 버전
     * @param authentication 현재 로그인
     * @return 200과 고친 문서. 버전이 다르면 409, 없거나 다른 소유자의 문서면 404
     */
    @PutMapping("/{uuid}")
    public DocumentView update(@PathVariable String uuid, @RequestBody DocumentInput input,
                               Authentication authentication) {
        return service.update(ownerId(authentication), uuid, input);
    }

    /**
     * 문서를 보관한다. 보관한 문서는 목록·공개 API에서 빠진다(STO-06). 복원은 CLI Runbook으로만 한다(OPEN-08).
     *
     * @param uuid           문서 UUID
     * @param authentication 현재 로그인
     * @return 204. 없거나 다른 소유자의 문서면 404
     */
    @PostMapping("/{uuid}/archive")
    public ResponseEntity<Void> archive(@PathVariable String uuid, Authentication authentication) {
        service.archive(ownerId(authentication), uuid);
        return ResponseEntity.noContent().build();
    }

    private static long ownerId(Authentication authentication) {
        return Long.parseLong(authentication.getName());
    }
}
