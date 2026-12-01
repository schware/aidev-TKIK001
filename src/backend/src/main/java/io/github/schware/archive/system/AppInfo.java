package io.github.schware.archive.system;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Component;

/**
 * 애플리케이션 버전과 적용된 DB 스키마 버전을 알려 준다. 시작 log와 ping API가 함께 쓴다.
 */
@Component
public class AppInfo {

    static final String UNKNOWN = "unknown";

    private final ObjectProvider<BuildProperties> buildProperties;
    private final ObjectProvider<Flyway> flyway;

    AppInfo(ObjectProvider<BuildProperties> buildProperties, ObjectProvider<Flyway> flyway) {
        this.buildProperties = buildProperties;
        this.flyway = flyway;
    }

    /**
     * @return build-info의 애플리케이션 버전. 없으면 {@code unknown}
     */
    public String version() {
        BuildProperties build = buildProperties.getIfAvailable();
        return build != null ? build.getVersion() : UNKNOWN;
    }

    /**
     * DB에서 Flyway 이력을 읽어 현재 스키마 버전을 돌려준다.
     *
     * @return 예: {@code 1}. Flyway가 없으면 {@code unknown}, 적용된 migration이 없으면 {@code none}
     * @throws org.flywaydb.core.api.FlywayException DB를 읽지 못할 때
     */
    public String schemaVersion() {
        Flyway f = flyway.getIfAvailable();
        if (f == null) {
            return UNKNOWN;
        }
        MigrationInfo current = f.info().current();
        return current != null ? current.getVersion().getVersion() : "none";
    }
}
