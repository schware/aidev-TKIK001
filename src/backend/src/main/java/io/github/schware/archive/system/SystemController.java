package io.github.schware.archive.system;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/**
 * 연결 확인용 API.
 *
 * <p>Next.js가 {@code /api/*}를 Spring Boot로 넘기는지 확인하는 데 쓴다(ARC-08, T-35 기본).
 * 로그인 없이 부를 수 있으며 문서 정보는 주지 않는다. D2에서 인가를 넣을 때 공개 경로로 남길지 다시 본다.
 */
@RestController
@RequestMapping("/api/system")
public class SystemController {

    private final AppInfo appInfo;

    SystemController(AppInfo appInfo) {
        this.appInfo = appInfo;
    }

    /**
     * 서비스가 살아 있는지와 적용된 DB 스키마 버전을 돌려준다.
     *
     * @return {@code status}는 항상 {@code ok}
     * @throws org.flywaydb.core.api.FlywayException DB를 읽지 못하면 500으로 응답된다
     */
    @GetMapping("/ping")
    public PingResponse ping() {
        return new PingResponse("ok", "archive-api", appInfo.version(), appInfo.schemaVersion(), Instant.now());
    }

    /**
     * {@link #ping()}의 응답.
     *
     * @param status        항상 {@code ok}
     * @param service       서비스 이름
     * @param version       애플리케이션 버전
     * @param schemaVersion 적용된 Flyway migration 버전
     * @param time          서버 시각(UTC)
     */
    public record PingResponse(String status, String service, String version, String schemaVersion, Instant time) {
    }
}
