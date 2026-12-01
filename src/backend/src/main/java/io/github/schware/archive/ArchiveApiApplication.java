package io.github.schware.archive;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * archive-api 진입점. 문서 메타데이터와 권한을 다루는 Spring Boot API 서버다(ARC-08).
 *
 * <p>설명: {@code docs/design/backend.md}
 */
@SpringBootApplication
public class ArchiveApiApplication {

    /**
     * 애플리케이션을 시작한다.
     *
     * @param args 명령행 인자
     */
    public static void main(String[] args) {
        SpringApplication.run(ArchiveApiApplication.class, args);
    }
}
