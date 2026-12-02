package io.github.schware.archive.document;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 로그인한 소유자의 문서 API (AUTHZ-01, AUTHZ-02, ARC-04).
 *
 * <p>D3에서는 상세 조회만 있다. 목록·생성·수정·보관은 D4~D5에서 더한다.
 * 이 경로는 {@code SecurityConfig}가 로그인한 {@code ADMIN}만 들여보내고, {@code AccountStatusFilter}가
 * {@code ACTIVE}인지 다시 본다. 여기서는 소유자 조건을 DB 조회에 건다. UUID를 안다고 다른 소유자의 문서를 보지 못한다.
 */
@RestController
@RequestMapping("/api/documents")
public class OwnerDocumentController {

    private static final Logger log = LoggerFactory.getLogger(OwnerDocumentController.class);

    private final DocumentRepository documents;

    /**
     * @param documents 문서 저장소
     */
    public OwnerDocumentController(DocumentRepository documents) {
        this.documents = documents;
    }

    /**
     * 소유자의 문서 하나를 돌려준다. 공개·비공개 모두.
     *
     * @param uuid           문서 UUID
     * @param authentication 현재 로그인. 이름은 GitHub 숫자 ID다
     * @return 200과 {@link OwnerDocument}. 다른 소유자의 문서이거나 없으면 404 {@code {"error":"not_found"}}
     */
    @GetMapping("/{uuid}")
    @Transactional(readOnly = true)
    public ResponseEntity<?> get(@PathVariable String uuid, Authentication authentication) {
        long ownerId = Long.parseLong(authentication.getName());
        return documents.findByUuidAndOwnerGithubId(uuid, ownerId)
                .<ResponseEntity<?>>map(doc -> ResponseEntity.ok(OwnerDocument.of(doc)))
                .orElseGet(() -> {
                    log.info("owner document not found");
                    return ResponseEntity.status(404).body(Map.of("error", "not_found"));
                });
    }

    /**
     * 소유자 문서 조회 응답.
     *
     * @param uuid      문서 UUID
     * @param scope     공개 범위 (파일 표기: {@code private}, {@code public})
     * @param title     제목
     * @param type      유형 (파일 표기)
     * @param summary   요약. 없으면 null
     * @param tags      Tag 목록
     * @param version   낙관적 버전 (STO-07)
     * @param createdAt 만든 시각 (UTC)
     * @param updatedAt 고친 시각 (UTC)
     */
    public record OwnerDocument(String uuid, String scope, String title, String type, String summary,
                                List<String> tags, long version, Instant createdAt, Instant updatedAt) {

        static OwnerDocument of(Document d) {
            return new OwnerDocument(d.getUuid(), d.getScope().fileValue(), d.getTitle(), d.getType().fileValue(),
                    d.getSummary(), d.getKeywordList(), d.getVersion(), d.getCreatedAt(), d.getUpdatedAt());
        }
    }
}
