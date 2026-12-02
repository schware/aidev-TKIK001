package io.github.schware.archive.history;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 변경 이력 commit (STO-01 6단계, T-16, T-19, TKIK001-D026, D027, D028). 테스트 이미지에 git이 필요하다. */
@Tag("security")
@ExtendWith(OutputCaptureExtension.class)
class DocumentHistoryTest {

    static final String UUID = "3f2a9c1b-0000-4000-8000-000000000001";

    @TempDir
    Path root;
    @TempDir
    Path home;
    GitRunner git;
    DocumentHistory history;

    @BeforeEach
    void setUp() throws Exception {
        for (String d : new String[]{"private/1001", "public", ".archive"}) {
            Files.createDirectories(root.resolve(d));
        }
        git = new GitRunner("git", root, Duration.ofSeconds(10), home);
        history = new DocumentHistory(git, root);
    }

    private List<String> subjects() {
        return git.run(List.of("log", "--format=%s")).stdout().lines().toList();
    }

    private List<String> tracked() {
        return git.run(List.of("ls-files")).stdout().lines().toList();
    }

    @Test
    void initCreatesRepositoryWithFirstCommit() {
        history.ensureRepository();
        assertThat(root.resolve(".git")).isDirectory();
        assertThat(subjects()).containsExactly("init");
        history.ensureRepository(); // 두 번 불러도 그대로
        assertThat(subjects()).containsExactly("init");
    }

    @Test
    void startupInitIncludesExistingDocumentsButLazyInitDoesNot() throws Exception {
        Files.writeString(root.resolve("public/20261201-" + UUID + ".md"), "existing");
        history.ensureRepository();
        assertThat(tracked()).containsExactly("public/20261201-" + UUID + ".md");

        Path other = Files.createTempDirectory("lazy");
        Files.createDirectories(other.resolve("public"));
        GitRunner g2 = new GitRunner("git", other, Duration.ofSeconds(10), home);
        DocumentHistory lazy = new DocumentHistory(g2, other);
        Files.writeString(other.resolve("public/20261201-" + UUID + ".md"), "new");
        assertThat(lazy.commit(DocumentHistory.Action.CREATE, UUID)).isTrue();
        assertThat(g2.run(List.of("log", "--format=%s")).stdout().lines().toList())
                .containsExactly("create " + UUID, "init");
    }

    @Test
    void commitUsesFixedMessageAndOnlyManagedPaths() throws Exception {
        history.ensureRepository();
        Files.writeString(root.resolve("private/1001/20261201-" + UUID + ".md"), "secret title and body");
        Files.writeString(root.resolve("notes.txt"), "outside managed paths");
        Files.writeString(root.resolve("private/1001/.tmp-123.md"), "temp");

        assertThat(history.commit(DocumentHistory.Action.CREATE, UUID)).isTrue();

        assertThat(subjects().getFirst()).isEqualTo("create " + UUID);
        assertThat(tracked()).containsExactly("private/1001/20261201-" + UUID + ".md");
        String log = git.run(List.of("log", "--format=%B")).stdout();
        assertThat(log).doesNotContain("secret");
    }

    @Test
    void t16_uuidWithNewlineOrOptionIsRejected() {
        history.ensureRepository();
        assertThatThrownBy(() -> history.commit(DocumentHistory.Action.UPDATE, UUID + "\nINJECT"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> history.commit(DocumentHistory.Action.UPDATE, "--amend"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nothingToCommitIsFine() {
        history.ensureRepository();
        assertThat(history.commit(DocumentHistory.Action.UPDATE, UUID)).isTrue();
        assertThat(history.status().uncommittedFiles()).isZero();
    }

    @Test
    void t19_commitFailureIsGitDirtyAndRecoveryCommitsLeftovers(CapturedOutput output) throws Exception {
        history.ensureRepository();
        Path file = root.resolve("public/20261201-" + UUID + ".md");
        Files.writeString(file, "v1");
        Path lock = root.resolve(".git/index.lock");
        Files.writeString(lock, ""); // 다른 git이 쓰는 중인 것처럼 만들어 commit을 실패시킨다

        assertThat(history.commit(DocumentHistory.Action.PUBLISH, UUID)).isFalse();

        DocumentHistory.Status dirty = history.status();
        assertThat(dirty.uncommittedFiles()).isEqualTo(1);
        assertThat(dirty.lastFailure()).contains("exit=");
        assertThat(output).contains("GIT_DIRTY git commit failed action=publish uuid=" + UUID).doesNotContain("v1");

        // 복구 절차: 원인을 없애고 남은 변경을 commit (다음 저장 때도 함께 들어간다)
        Files.delete(lock);
        assertThat(history.commit(DocumentHistory.Action.PENDING, null)).isTrue();
        DocumentHistory.Status clean = history.status();
        assertThat(clean.uncommittedFiles()).isZero();
        assertThat(clean.lastFailure()).isNull();
        assertThat(clean.lastCommitAt()).isNotNull();
        assertThat(subjects().getFirst()).isEqualTo("pending");
    }

    @Test
    void missingGitDoesNotThrowFromCommit(CapturedOutput output) {
        DocumentHistory broken = new DocumentHistory(new GitRunner("/nonexistent/git", root, Duration.ofSeconds(1), home), root);
        assertThat(broken.commit(DocumentHistory.Action.CREATE, UUID)).isFalse();
        assertThat(broken.status().available()).isTrue(); // .git이 없어 명령을 부르지 않았다
        assertThat(output).contains("GIT_DIRTY");
    }

    @Test
    void archiveMoveIsRecorded() throws Exception {
        history.ensureRepository();
        Path active = root.resolve("private/1001/20261201-" + UUID + ".md");
        Files.writeString(active, "x");
        history.commit(DocumentHistory.Action.CREATE, UUID);
        Files.createDirectories(root.resolve(".archive/private/1001"));
        Files.move(active, root.resolve(".archive/private/1001/20261201-" + UUID + ".md"));

        assertThat(history.commit(DocumentHistory.Action.ARCHIVE, UUID)).isTrue();
        assertThat(tracked()).containsExactly(".archive/private/1001/20261201-" + UUID + ".md");
        assertThat(subjects()).containsExactly("archive " + UUID, "create " + UUID, "init");
    }
}
