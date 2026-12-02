package io.github.schware.archive.history;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** git 실행 방어 (T-16, OPS-03, TKIK001-D028). 테스트 이미지에 git이 있어야 한다(scripts/gradle-jdk.Dockerfile). */
@Tag("security")
class GitRunnerTest {

    @TempDir
    Path repo;
    @TempDir
    Path home;

    GitRunner git() {
        return new GitRunner("git", repo, Duration.ofSeconds(10), home);
    }

    @Test
    void t16_argumentsAreNotInterpretedByAShell() throws Exception {
        git().run(List.of("init", "-q"));
        Path pwned = repo.resolve("pwned");
        GitRunner.Result r = git().run(List.of("status", "--", "$(touch " + pwned + ")", "; touch " + pwned, "`touch " + pwned + "`"));
        assertThat(r.ok()).isTrue();
        assertThat(Files.exists(pwned)).isFalse();
    }

    @Test
    void t16_optionLookingInputAfterDoubleDashIsAPath() {
        git().run(List.of("init", "-q"));
        GitRunner.Result r = git().run(List.of("add", "--", "--exec=touch x"));
        assertThat(r.ok()).isFalse(); // 그런 경로가 없을 뿐, 옵션으로 해석되지 않는다
        assertThat(Files.exists(repo.resolve("x"))).isFalse();
    }

    @Test
    void t16_timeoutKillsTheProcess() {
        GitRunner slow = new GitRunner("sleep", repo, Duration.ofMillis(300), home);
        long start = System.nanoTime();
        assertThatThrownBy(() -> slow.run(List.of("5"))).isInstanceOf(GitException.class).hasMessageContaining("timed out");
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(4));
    }

    @Test
    void missingExecutableIsAGitException() {
        GitRunner none = new GitRunner("/nonexistent/git", repo, Duration.ofSeconds(1), home);
        assertThatThrownBy(() -> none.run(List.of("status"))).isInstanceOf(GitException.class);
    }

    @Test
    void userAndSystemConfigAreNotRead() throws Exception {
        Files.writeString(home.resolve(".gitconfig"), "[user]\n\tname = leaked\n");
        git().run(List.of("init", "-q"));
        GitRunner.Result r = git().run(List.of("config", "--get", "user.name"));
        assertThat(r.stdout()).doesNotContain("leaked");
    }
}
