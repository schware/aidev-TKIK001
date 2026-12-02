package io.github.schware.archive.history;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 문서 변경 이력을 서버 안 Git에 commit한다 (STO-01 6단계, TKIK001-D027, D028).
 *
 * <ul>
 *   <li>저장소는 {@code contents/}다. 원격·push는 없다(D027).</li>
 *   <li>stage는 관리 경로({@code private/}, {@code public/}, {@code .archive/})만 한다.</li>
 *   <li>commit 메시지는 {@code <동작> <UUID>} 고정 형식이다. 제목·본문·사용자 입력은 넣지 않는다(T-16).</li>
 *   <li>commit 실패는 저장 실패가 아니다. ERROR log {@code GIT_DIRTY}를 남기고 예외를 던지지 않는다.
 *       남은 변경은 다음 commit 때 함께 들어간다(D026, D027).</li>
 *   <li>Git을 건드리는 것은 이 앱 하나뿐이다. 동시에 두 commit이 돌지 않게 메서드를 직렬화한다(STO-09 단순화).</li>
 * </ul>
 */
public class DocumentHistory {

    private static final Logger log = LoggerFactory.getLogger(DocumentHistory.class);

    /** 관리 경로 (DOC-01) */
    static final List<String> MANAGED = List.of("private", "public", ".archive");
    private static final Pattern UUID =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    private final GitRunner git;
    private final Path root;
    private volatile Instant lastFailureAt;
    private volatile String lastFailure;

    /**
     * @param git  git 실행
     * @param root 저장소 폴더 ({@code contents/})
     */
    public DocumentHistory(GitRunner git, Path root) {
        this.git = git;
        this.root = root;
    }

    /** commit 동작 (메시지 앞부분) */
    public enum Action {
        CREATE("create"), UPDATE("update"), PUBLISH("publish"), UNPUBLISH("unpublish"), ARCHIVE("archive"),
        /** 남은 변경을 손으로 commit할 때 (복구 절차) */
        PENDING("pending");

        private final String word;

        Action(String word) {
            this.word = word;
        }
    }

    /**
     * 앱 시작 때 부른다. 저장소가 없으면 만들고, 이미 있는 문서를 첫 commit({@code init})에 담는다.
     *
     * @throws GitException git이 없거나 초기화에 실패했을 때
     */
    public synchronized void ensureRepository() {
        ensureRepository(true);
    }

    /**
     * 저장소가 없으면 만든다: {@code git init}, 임시 파일 제외, 첫 commit.
     *
     * @param stageExisting true면 이미 있는 문서를 첫 commit에 담는다(앱 시작).
     *                      false면 빈 첫 commit만 만든다(저장 중 다시 만들 때, 변경이 init에 섞이지 않게)
     * @throws GitException git이 없거나 초기화에 실패했을 때
     */
    private void ensureRepository(boolean stageExisting) {
        if (Files.isDirectory(root.resolve(".git"))) {
            return;
        }
        check(git.run(List.of("init", "-q")), "init");
        try {
            Files.writeString(root.resolve(".git/info/exclude"), "# 저장 중 임시 파일 (DocumentFileStore)\n.tmp-*\n");
        } catch (IOException e) {
            throw new GitException("cannot write git exclude file", e);
        }
        if (stageExisting) {
            stageManaged();
        }
        check(git.run(List.of("commit", "-q", "--allow-empty", "-m", "init")), "commit");
        log.info("git history initialized repository={}", root);
    }

    /**
     * 관리 경로의 변경을 commit한다. 실패해도 예외를 던지지 않는다.
     *
     * @param action 동작
     * @param uuid   문서 UUID ({@link Action#PENDING}이면 null)
     * @return commit했거나 바뀐 것이 없으면 true, 실패하면 false
     */
    public synchronized boolean commit(Action action, String uuid) {
        String message = action.word + (uuid == null ? "" : " " + uuid);
        if (uuid != null && !UUID.matcher(uuid).matches()) {
            throw new IllegalArgumentException("uuid is not valid");
        }
        try {
            ensureRepository(false);
            stageManaged();
            GitRunner.Result r = git.run(List.of("commit", "-q", "--no-verify", "-m", message));
            if (r.ok() || r.stdout().contains("nothing to commit") || r.stdout().contains("nothing added to commit")) {
                lastFailure = null;
                lastFailureAt = null;
                return true;
            }
            fail(action, uuid, "exit=" + r.exitCode() + " " + r.errorSummary());
            return false;
        } catch (GitException e) {
            fail(action, uuid, e.getMessage());
            return false;
        }
    }

    /**
     * 지금 Git 상태 (관리 상태 화면, OPS-07). 기록을 쌓지 않고 그때 계산한다(D026).
     *
     * @return git 사용 가능 여부, 미커밋 변경 수({@code GIT_DIRTY}), 마지막 commit 시각, 마지막 실패
     */
    public synchronized Status status() {
        try {
            if (!Files.isDirectory(root.resolve(".git"))) {
                return new Status(true, -1, null, lastFailure, lastFailureAt);
            }
            List<String> args = new ArrayList<>(List.of("status", "--porcelain=v1", "--untracked-files=all", "--"));
            args.addAll(MANAGED);
            GitRunner.Result st = git.run(args);
            long dirty = st.ok() ? st.stdout().lines().filter(l -> !l.isBlank()).count() : -1;
            GitRunner.Result last = git.run(List.of("log", "-1", "--format=%cI"));
            Instant lastCommit = last.ok() && !last.stdout().isBlank()
                    ? java.time.OffsetDateTime.parse(last.stdout().strip()).toInstant() : null;
            return new Status(true, dirty, lastCommit, lastFailure, lastFailureAt);
        } catch (GitException e) {
            return new Status(false, -1, null, e.getMessage(), Instant.now());
        }
    }

    private void stageManaged() {
        List<String> args = new ArrayList<>(List.of("add", "-A", "--"));
        for (String dir : MANAGED) {
            if (Files.isDirectory(root.resolve(dir))) {
                args.add(dir);
            }
        }
        if (args.size() > 3) {
            check(git.run(args), "add");
        }
    }

    private static void check(GitRunner.Result r, String step) {
        if (!r.ok()) {
            throw new GitException("git " + step + " failed exit=" + r.exitCode() + " " + r.errorSummary());
        }
    }

    private void fail(Action action, String uuid, String reason) {
        lastFailure = reason;
        lastFailureAt = Instant.now();
        log.error("GIT_DIRTY git commit failed action={} uuid={} reason={}", action.word, uuid, reason);
    }

    /**
     * Git 상태.
     *
     * @param available        git을 실행할 수 있으면 true
     * @param uncommittedFiles 관리 경로의 미커밋 변경 파일 수 ({@code GIT_DIRTY}). 모르면 -1
     * @param lastCommitAt     마지막 commit 시각. 없으면 null
     * @param lastFailure      마지막 commit 실패 사유. 그 뒤 성공했으면 null
     * @param lastFailureAt    마지막 실패 시각
     */
    public record Status(boolean available, long uncommittedFiles, Instant lastCommitAt, String lastFailure,
                         Instant lastFailureAt) {
    }
}
