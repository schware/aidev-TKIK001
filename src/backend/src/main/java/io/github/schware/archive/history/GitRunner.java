package io.github.schware.archive.history;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * {@code git} 명령을 안전하게 실행한다 (OPS-03, T-16, TKIK001-D028).
 *
 * <ul>
 *   <li>셸을 거치지 않는다. {@link ProcessBuilder}에 인자 배열로 넘긴다.</li>
 *   <li>작업 폴더는 생성자에서 받은 저장소로 고정하고 {@code -C}로 지정한다.</li>
 *   <li>환경 변수는 비우고 필요한 것만 넣는다. 시스템·사용자 Git 설정을 읽지 않는다. 작성자는 고정값이다.</li>
 *   <li>시간 제한을 넘으면 프로세스를 강제로 끝낸다.</li>
 *   <li>표준 출력·오류는 각각 최대 {@value #MAX_OUTPUT}바이트까지만 읽는다.</li>
 * </ul>
 */
public class GitRunner {

    /** 출력 최대 바이트 */
    static final int MAX_OUTPUT = 64 * 1024;

    private final String executable;
    private final Path repository;
    private final Duration timeout;
    private final Path home;

    /**
     * @param executable 실행 파일 ({@code git}). 테스트에서만 다른 값을 쓴다(그때는 {@code -C}를 붙이지 않는다)
     * @param repository 저장소 폴더 ({@code contents/})
     * @param timeout    명령 하나의 시간 제한
     * @param home       {@code HOME} 환경 변수로 쓸 빈 폴더 (사용자 설정을 읽지 않게)
     */
    public GitRunner(String executable, Path repository, Duration timeout, Path home) {
        this.executable = executable;
        this.repository = repository;
        this.timeout = timeout;
        this.home = home;
    }

    /**
     * {@code git -C <저장소> <args...>}를 실행한다.
     *
     * @param args git 하위 명령과 인자. 각 원소는 그대로 한 인자가 된다(셸 해석 없음)
     * @return 종료 코드와 출력
     * @throws GitException 실행 파일이 없거나 시간 제한을 넘었을 때
     */
    public Result run(List<String> args) {
        List<String> command = new ArrayList<>(args.size() + 3);
        command.add(executable);
        if ("git".equals(executable) || executable.endsWith("/git")) {
            command.add("-C");
            command.add(repository.toString());
        }
        command.addAll(args);
        ProcessBuilder pb = new ProcessBuilder(command).directory(repository.toFile());
        Map<String, String> env = pb.environment();
        String path = env.getOrDefault("PATH", "/usr/local/bin:/usr/bin:/bin");
        env.clear();
        env.put("PATH", path);
        env.put("HOME", home.toString());
        env.put("LANG", "C.UTF-8");
        env.put("GIT_CONFIG_NOSYSTEM", "1");
        env.put("GIT_CONFIG_GLOBAL", "/dev/null");
        env.put("GIT_TERMINAL_PROMPT", "0");
        env.put("GIT_AUTHOR_NAME", "archive-api");
        env.put("GIT_AUTHOR_EMAIL", "archive-api@localhost");
        env.put("GIT_COMMITTER_NAME", "archive-api");
        env.put("GIT_COMMITTER_EMAIL", "archive-api@localhost");
        Process p;
        try {
            p = pb.start();
        } catch (IOException e) {
            throw new GitException("git is not available", e);
        }
        try {
            p.getOutputStream().close(); // git이 입력을 기다리지 않게 표준 입력을 닫는다
        } catch (IOException e) {
            p.destroyForcibly();
            throw new GitException("git stdin could not be closed", e);
        }
        CompletableFuture<String> out = CompletableFuture.supplyAsync(() -> read(p.getInputStream()));
        CompletableFuture<String> err = CompletableFuture.supplyAsync(() -> read(p.getErrorStream()));
        try {
            if (!p.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                p.destroyForcibly();
                throw new GitException("git command timed out after " + timeout.toMillis() + "ms: " + args.getFirst());
            }
            return new Result(p.exitValue(), out.get(5, TimeUnit.SECONDS), err.get(5, TimeUnit.SECONDS));
        } catch (InterruptedException e) {
            p.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new GitException("git command interrupted", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new GitException("git output could not be read", e);
        }
    }

    private static String read(InputStream in) {
        try (in) {
            byte[] bytes = in.readNBytes(MAX_OUTPUT);
            in.transferTo(OutputStreamDiscard.INSTANCE);
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * 실행 결과.
     *
     * @param exitCode 종료 코드 (0이 성공)
     * @param stdout   표준 출력 (최대 {@value GitRunner#MAX_OUTPUT}바이트)
     * @param stderr   표준 오류 (최대 {@value GitRunner#MAX_OUTPUT}바이트)
     */
    public record Result(int exitCode, String stdout, String stderr) {

        /**
         * @return 종료 코드가 0이면 true
         */
        public boolean ok() {
            return exitCode == 0;
        }

        /**
         * log에 남길 표준 오류 요약. 한 줄, 최대 200자.
         *
         * @return 요약
         */
        public String errorSummary() {
            String s = stderr.strip().replaceAll("\\s+", " ");
            return s.length() > 200 ? s.substring(0, 200) + "…" : s;
        }
    }

    /** 남은 출력을 버린다(프로세스가 출력 버퍼에 막히지 않게). */
    private static final class OutputStreamDiscard extends java.io.OutputStream {
        static final OutputStreamDiscard INSTANCE = new OutputStreamDiscard();

        @Override
        public void write(int b) {
        }

        @Override
        public void write(byte[] b, int off, int len) {
        }
    }
}
