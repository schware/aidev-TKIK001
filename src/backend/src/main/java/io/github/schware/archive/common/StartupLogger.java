package io.github.schware.archive.common;

import io.github.schware.archive.system.AppInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * 시작과 종료를 INFO log로 남긴다 (code-standards §1).
 *
 * <p>시작 log에는 버전, DB 위치, 스키마 버전, 포트를 남긴다. DB 계정과 비밀번호는 남기지 않는다.
 */
@Component
public class StartupLogger {

    private static final Logger log = LoggerFactory.getLogger(StartupLogger.class);

    private final AppInfo appInfo;
    private final Environment environment;

    StartupLogger(AppInfo appInfo, Environment environment) {
        this.appInfo = appInfo;
        this.environment = environment;
    }

    @EventListener(ApplicationReadyEvent.class)
    void logStartup() {
        log.info("archive-api started version={} db={}/{} schemaVersion={} port={}",
                appInfo.version(),
                environment.getProperty("DB_HOST", "127.0.0.1"),
                environment.getProperty("DB_NAME", "archive"),
                appInfo.schemaVersion(),
                environment.getProperty("local.server.port"));
    }

    @EventListener(ContextClosedEvent.class)
    void logShutdown() {
        log.info("archive-api stopping");
    }
}
