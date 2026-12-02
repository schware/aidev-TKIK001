package io.github.schware.archive.auth;

import io.github.schware.archive.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static io.github.schware.archive.auth.AuthTestSupport.OWNER_ID;
import static io.github.schware.archive.auth.AuthTestSupport.STRANGER_ID;
import static org.assertj.core.api.Assertions.assertThat;

/** T-06: bootstrap ADMIN만 생성되고, 기존 행을 덮어쓰지 않는다 (AUTH-05). */
@Tag("security")
@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class BootstrapAdminInitializerTest {

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    BootstrapAdminInitializer initializer;

    @BeforeEach
    void reset() {
        AuthTestSupport.resetUsers(jdbc);
    }

    @Test
    void emptyTableCreatesOnlyTheConfiguredOwnerAsActiveAdmin() {
        assertThat(initializer.bootstrap()).isTrue();

        assertThat(AuthTestSupport.countUsers(jdbc)).isEqualTo(1);
        assertThat(jdbc.queryForMap("SELECT github_id, role, status FROM users"))
                .containsEntry("github_id", OWNER_ID)
                .containsEntry("role", "ADMIN")
                .containsEntry("status", "ACTIVE");
    }

    @Test
    void existingDisabledOwnerIsNotReactivated() {
        AuthTestSupport.insertUser(jdbc, OWNER_ID, "DISABLED");

        assertThat(initializer.bootstrap()).isFalse();

        assertThat(AuthTestSupport.countUsers(jdbc)).isEqualTo(1);
        assertThat(AuthTestSupport.statusOf(jdbc, OWNER_ID)).isEqualTo("DISABLED");
    }

    @Test
    void otherExistingRowPreventsBootstrapAndNothingIsPromoted() {
        AuthTestSupport.insertUser(jdbc, STRANGER_ID, "DISABLED");

        assertThat(initializer.bootstrap()).isFalse();

        assertThat(AuthTestSupport.countUsers(jdbc)).isEqualTo(1);
        assertThat(AuthTestSupport.statusOf(jdbc, STRANGER_ID)).isEqualTo("DISABLED");
    }

    @Test
    void runningTwiceDoesNotCreateSecondRow() {
        initializer.bootstrap();
        initializer.bootstrap();

        assertThat(AuthTestSupport.countUsers(jdbc)).isEqualTo(1);
    }
}
