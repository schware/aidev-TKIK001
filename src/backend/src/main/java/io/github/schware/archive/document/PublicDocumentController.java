package io.github.schware.archive.document;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import java.util.Map;

/**
 * 로그인 없이 쓰는 공개 문서 읽기 API (AUTHZ-03, TKIK001-D016).
 *
 * <p>{@code SecurityConfig}가 로그인 없이 여는 문서 경로는 이 API의 GET 하나뿐이다.
 */
@RestController
@RequestMapping("/api/public/documents")
public class PublicDocumentController {

    private static final Logger log = LoggerFactory.getLogger(PublicDocumentController.class);

    /** 형식 오류·비공개·없음에 모두 같은 본문을 준다. 어느 경우인지 드러내지 않는다. */
    static final Map<String, String> NOT_FOUND = Map.of("error", "not_found");

    private final PublicDocumentService service;

    /**
     * @param service 공개 문서 읽기
     */
    public PublicDocumentController(PublicDocumentService service) {
        this.service = service;
    }

    /**
     * 공개 문서 목록 (TKIK001-D024). 본문 없음. Tag·검색어로 좁힐 수 있다.
     *
     * @param tag Tag 하나. 없으면 조건 없음
     * @param q   검색어 (TKIK001-D025). 없으면 조건 없음
     * @return 공개 문서만. 검색어·Tag가 규칙에 맞지 않으면 400
     */
    @GetMapping
    public List<PublicListItem> list(@RequestParam(required = false) String tag,
                                     @RequestParam(required = false) String q) {
        return service.list(tag, q);
    }

    /**
     * 공개 문서 하나를 돌려준다.
     *
     * @param id UUID 앞 8자리 또는 전체 UUID (소문자)
     * @return 200과 {@link PublicDocument}. 형식이 틀렸거나, 비공개이거나, 없으면 404와
     *         {@code {"error":"not_found"}} (세 경우의 응답이 같다)
     */
    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable String id) {
        return service.find(id)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> {
                    // 비공개인지 없는지는 log에서도 나누지 않는다. 요청 id는 요청 log의 path에 이미 있다.
                    log.info("public document not found");
                    return ResponseEntity.status(404).body(NOT_FOUND);
                });
    }
}
