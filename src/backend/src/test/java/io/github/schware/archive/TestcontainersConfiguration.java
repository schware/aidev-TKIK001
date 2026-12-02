package io.github.schware.archive;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

/**
 * DB가 필요한 테스트용 MySQL 8.4 컨테이너 (TKIK001-D015).
 *
 * <ul>
 *   <li>테스트 JVM 하나에서 컨테이너 하나를 모든 테스트 컨텍스트가 같이 쓴다.</li>
 *   <li>데이터 폴더를 메모리(tmpfs)에 둔다. 디스크에서는 MySQL 초기화가 2분을 넘겨 시작에 실패한 적이 있다(2026-12-02).</li>
 *   <li>테스트끼리 데이터가 섞이지 않게 각 테스트가 시작할 때 필요한 테이블을 비운다.</li>
 * </ul>
 * 실행: {@code src/backend/scripts/gradle.sh --with-docker test}
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    private static final MySQLContainer MYSQL = new MySQLContainer(DockerImageName.parse("mysql:8.4"))
            .withTmpFs(Map.of("/var/lib/mysql", "rw"))
            .withStartupTimeout(Duration.ofMinutes(5));

    /** 테스트용 문서 루트 ({@code application-test.properties}의 ARCHIVE_CONTENTS_DIR와 같은 곳) */
    public static final Path CONTENTS = Path.of(System.getProperty("java.io.tmpdir"), "archive-test-contents");

    static {
        try {
            Files.createDirectories(CONTENTS);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Bean
    @ServiceConnection
    MySQLContainer mysqlContainer() {
        return MYSQL;
    }
}
