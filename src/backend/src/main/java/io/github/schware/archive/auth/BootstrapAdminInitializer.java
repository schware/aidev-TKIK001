package io.github.schware.archive.auth;

import io.github.schware.archive.user.AccountStatus;
import io.github.schware.archive.user.Role;
import io.github.schware.archive.user.User;
import io.github.schware.archive.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/**
 * 시작할 때 소유자 계정을 준비한다 (AUTH-05).
 *
 * <ul>
 *   <li>사용자 테이블이 비어 있으면 {@code BOOTSTRAP_ADMIN_GITHUB_ID}로 {@code ADMIN/ACTIVE} 사용자 하나를 만든다.</li>
 *   <li>행이 하나라도 있으면 아무것도 바꾸지 않는다. 기존 행의 역할·상태를 덮어쓰지 않는다.</li>
 *   <li>행은 있는데 {@code ACTIVE} ADMIN이 없으면 자동으로 고치지 않고 WARN log만 남긴다.
 *       복구는 Impl-Ops §7 "계정 DB 유실"의 오프라인 절차로 한다.</li>
 * </ul>
 */
@Component
public class BootstrapAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminInitializer.class);

    private final UserRepository users;
    private final AuthProperties properties;
    private final Clock clock;

    BootstrapAdminInitializer(UserRepository users, AuthProperties properties) {
        this.users = users;
        this.properties = properties;
        this.clock = Clock.systemUTC();
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        bootstrap();
    }

    /**
     * 위 규칙대로 소유자 계정을 준비한다.
     *
     * @return 이번에 소유자 행을 만들었으면 true
     */
    @Transactional
    public boolean bootstrap() {
        if (users.count() == 0) {
            users.save(new User(properties.bootstrapAdminGithubId(), null, Role.ADMIN, AccountStatus.ACTIVE,
                    Instant.now(clock)));
            log.info("bootstrap admin created (users table was empty)");
            return true;
        }
        if (!users.existsByRoleAndStatus(Role.ADMIN, AccountStatus.ACTIVE)) {
            log.warn("no ACTIVE ADMIN user exists; login will fail. "
                    + "Not repairing automatically - use the offline recovery runbook (Impl-Ops §7)");
        }
        return false;
    }
}
