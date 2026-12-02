package io.github.schware.archive.document;

import io.github.schware.archive.common.value.InvalidFileValueException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 로그인한 소유자의 문서 API (AUTHZ-01, AUTHZ-02, ARC-04, STO-01, STO-05).
 *
 * <p>이 경로는 {@code SecurityConfig}가 로그인한 {@code ADMIN}만 들여보내고, {@code AccountStatusFilter}가
 * {@code ACTIVE}인지 다시 본다. GET이 아닌 요청은 CSRF 헤더가 필요하다(SEC-03). {@link DocumentService}는
 * 소유자 조건을 DB 조회에 건다. UUID를 안다고 다른 소유자의 문서를 보거나 바꾸지 못한다(404).
 *
 * <p>오류 응답은 {@link DocumentApiErrors}가 만든다. 검색·Tag 필터는 D6에서 더한다.
 */
@RestController
@RequestMapping("/api/documents")
public class OwnerDocumentController {

    private final DocumentService service;
    private final PublicDocumentService publicDocuments;

    /**
     * @param service         문서 서비스
     * @param publicDocuments 공개 주소 계산
     */
    public OwnerDocumentController(DocumentService service, PublicDocumentService publicDocuments) {
        this.service = service;
        this.publicDocuments = publicDocuments;
    }

    /**
     * 소유자의 활성 문서 목록 (본문 없음). 보관한 문서는 나오지 않는다(STO-06). Tag·검색어로 좁힐 수 있다(TKIK001-D025).
     *
     * @param tag            Tag 하나 (전체 일치). 없으면 조건 없음
     * @param q              검색어 (제목·요약·Tag). 없으면 조건 없음
     * @param authentication 현재 로그인
     * @return 고친 시각이 늦은 순서, 최대 1,000개
     */
    @GetMapping
    public List<DocumentSummary> list(@RequestParam(required = false) String tag,
                                      @RequestParam(required = false) String q,
                                      Authentication authentication) {
        return service.search(ownerId(authentication), tag, q);
    }

    /**
     * 내 문서의 Tag별 문서 수 (Tag 모아보기, SRCH-02).
     *
     * @param authentication 현재 로그인
     * @return 많은 순
     */
    @GetMapping("/tags")
    public List<TagCounts.TagCount> tags(Authentication authentication) {
        return service.tags(ownerId(authentication));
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
        return withPublicPath(service.read(ownerId(authentication), uuid));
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
     * 문서를 공개한다 (STO-03, ARC-05). 공개는 명시적 동작이라 {@code confirm: true}가 있어야 한다.
     *
     * @param uuid           문서 UUID
     * @param request        {@code {"version": n, "confirm": true}}
     * @param authentication 현재 로그인
     * @return 200과 공개된 문서(공개 주소 포함). confirm이 없으면 400, 버전이 다르면 409
     */
    @PostMapping("/{uuid}/publish")
    public DocumentView publish(@PathVariable String uuid, @RequestBody ScopeRequest request,
                                Authentication authentication) {
        if (request == null || !Boolean.TRUE.equals(request.confirm())) {
            throw new InvalidFileValueException("publish requires confirm=true");
        }
        return withPublicPath(service.changeScope(ownerId(authentication), uuid, DocumentScope.PUBLIC,
                request.version()));
    }

    /**
     * 문서 공개를 해제한다 (STO-03). 공개 주소는 바로 404가 된다.
     *
     * @param uuid           문서 UUID
     * @param request        {@code {"version": n}}
     * @param authentication 현재 로그인
     * @return 200과 비공개가 된 문서. 버전이 다르면 409
     */
    @PostMapping("/{uuid}/unpublish")
    public DocumentView unpublish(@PathVariable String uuid, @RequestBody ScopeRequest request,
                                  Authentication authentication) {
        return service.changeScope(ownerId(authentication), uuid, DocumentScope.PRIVATE,
                request == null ? null : request.version());
    }

    /**
     * 공개·공개 해제 요청.
     *
     * @param version 마지막으로 읽은 버전 (STO-07)
     * @param confirm 공개할 때 확인 동작을 거쳤으면 true (STO-03)
     */
    public record ScopeRequest(Long version, Boolean confirm) {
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

    private DocumentView withPublicPath(DocumentView view) {
        return "public".equals(view.scope())
                ? publicDocuments.pagePathOf(view.uuid()).map(view::withPublicPath).orElse(view)
                : view;
    }

    private static long ownerId(Authentication authentication) {
        return Long.parseLong(authentication.getName());
    }
}
