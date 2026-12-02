package io.github.schware.archive.document;

import io.github.schware.archive.history.DocumentHistory;
import io.github.schware.archive.system.AppInfo;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/**
 * 관리 상태와 Re-index API (OPS-07, IDX, TKIK001-D026, D029). {@code /api/admin/**}는 로그인한 {@code ADMIN}만.
 *
 * <p>상태는 기록을 쌓지 않고 부를 때 계산한다(D026).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final ReindexService reindex;
    private final DocumentHistory history;
    private final DocumentRepository documents;
    private final AppInfo appInfo;

    /**
     * @param reindex   Re-index
     * @param history   Git 변경 이력
     * @param documents 문서 인덱스 (개수)
     * @param appInfo   버전·스키마 버전
     */
    public AdminController(ReindexService reindex, DocumentHistory history, DocumentRepository documents,
                           AppInfo appInfo) {
        this.reindex = reindex;
        this.history = history;
        this.documents = documents;
        this.appInfo = appInfo;
    }

    /**
     * 관리 상태: 서비스, 문서 색인 수, Git, 마지막 Re-index.
     *
     * @param authentication 현재 로그인
     * @return 상태
     */
    @GetMapping("/status")
    public Status status(Authentication authentication) {
        long owner = Long.parseLong(authentication.getName());
        return new Status(appInfo.version(), appInfo.schemaVersion(), Instant.now(),
                documents.findByOwnerGithubId(owner).size(), history.status(), reindex.lastReport());
    }

    /**
     * Re-index를 실행한다 (D029: 소유자가 누를 때만). 실행 중 문서 쓰기는 기다린다.
     *
     * @param authentication 현재 로그인
     * @return 보고서
     */
    @PostMapping("/reindex")
    public ReindexReport runReindex(Authentication authentication) {
        return reindex.run(Long.parseLong(authentication.getName()));
    }

    /**
     * 관리 상태.
     *
     * @param version       앱 버전
     * @param schemaVersion DB 스키마 버전
     * @param serverTime    서버 시각 (UTC)
     * @param indexedDocuments 내 문서 색인 행 수
     * @param git           Git 이력 상태 ({@code GIT_DIRTY} 포함)
     * @param lastReindex   마지막 Re-index 보고서. 재기동 후 없으면 null
     */
    public record Status(String version, String schemaVersion, Instant serverTime, int indexedDocuments,
                         DocumentHistory.Status git, ReindexReport lastReindex) {
    }
}
