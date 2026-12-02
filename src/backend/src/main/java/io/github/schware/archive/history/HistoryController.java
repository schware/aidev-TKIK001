package io.github.schware.archive.history;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 변경 이력(Git) 상태와 복구 API (OPS-07 일부, T-19, TKIK001-D026, D027).
 *
 * <p>{@code /api/admin/**}는 로그인한 {@code ADMIN}만 쓴다({@code SecurityConfig}). 관리 상태 화면 전체는 D9.
 */
@RestController
@RequestMapping("/api/admin/history")
public class HistoryController {

    private final DocumentHistory history;

    /**
     * @param history 변경 이력
     */
    public HistoryController(DocumentHistory history) {
        this.history = history;
    }

    /**
     * Git 상태: 미커밋 변경 수({@code GIT_DIRTY}), 마지막 commit, 마지막 실패.
     *
     * @return 상태
     */
    @GetMapping
    public DocumentHistory.Status status() {
        return history.status();
    }

    /**
     * 남은 변경을 지금 commit한다 (복구 절차, T-19). 다음 저장 때도 자동으로 함께 commit된다.
     *
     * @return commit 뒤 상태
     */
    @PostMapping("/commit")
    public DocumentHistory.Status commitPending() {
        history.commit(DocumentHistory.Action.PENDING, null);
        return history.status();
    }
}
