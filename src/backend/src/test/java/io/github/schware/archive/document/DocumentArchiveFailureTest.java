package io.github.schware.archive.document;

import io.github.schware.archive.TestcontainersConfiguration;
import io.github.schware.archive.document.file.DocumentFileStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;

/**
 * 보관 중 DB 실패 처리 (T-21, STO-05).
 *
 * <p>DB 실패는 이렇게 만든다: 파일을 옮긴 직후(스파이한 {@code move}) 인덱스 행을 JDBC로 지운다. 그러면 보관
 * 트랜잭션이 행을 찾지 못해 실패하고, 서비스는 파일을 원래 자리로 되돌려야 한다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class DocumentArchiveFailureTest {

    static final long OWNER_ID = 1001L;
    static final String UUID = "aaaa0000-0000-4000-8000-000000000021";
    static final String PATH = "private/1001/20261201-" + UUID + ".md";

    @Autowired
    DocumentService service;
    @Autowired
    JdbcTemplate jdbc;
    @MockitoSpyBean
    DocumentFileStore store;

    @BeforeEach
    void seed() {
        reset(store);
        jdbc.update("DELETE FROM audit_events");
        jdbc.update("DELETE FROM documents");
        jdbc.update("DELETE FROM users");
        ContentsTestSupport.clean();
        jdbc.update("INSERT INTO users (github_id, login, role, status, created_at, updated_at) "
                + "VALUES (?, 'u', 'ADMIN', 'ACTIVE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))", OWNER_ID);
        jdbc.update("INSERT INTO documents (uuid, file_path, owner_github_id, scope, title, type, version, created_at, "
                + "updated_at) VALUES (?, ?, ?, 'PRIVATE', 't', 'THOUGHT', 0, '2026-12-01 00:00:00', "
                + "'2026-12-01 00:00:00')", UUID, PATH, OWNER_ID);
        ContentsTestSupport.writeFile(PATH, UUID, OWNER_ID, "private", "t", "thought", List.of(),
                Instant.parse("2026-12-01T00:00:00Z"), "keep me");
    }

    /** 첫 move(보관)는 실제로 옮긴 뒤 인덱스 행을 지운다. 두 번째 move(되돌리기)는 실제로 한다. */
    private void failDbAfterFirstMove() {
        doAnswer(inv -> {
            inv.callRealMethod();
            jdbc.update("DELETE FROM documents WHERE uuid = ?", UUID);
            return null;
        }).doCallRealMethod().when(store).move(anyString(), anyString());
    }

    @Test
    void t21_dbFailureRestoresFile() {
        failDbAfterFirstMove();

        assertThatThrownBy(() -> service.archive(OWNER_ID, UUID)).isInstanceOf(RuntimeException.class);

        assertThat(ContentsTestSupport.exists(PATH)).isTrue();
        assertThat(ContentsTestSupport.exists(".archive/" + PATH)).isFalse();
        assertThat(ContentsTestSupport.read(PATH)).contains("keep me");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_events", Integer.class)).isZero();
    }

    @Test
    void t21_restoreFailureIsLoggedAsOperationFailure(CapturedOutput output) {
        doAnswer(inv -> {
            inv.callRealMethod();
            jdbc.update("DELETE FROM documents WHERE uuid = ?", UUID);
            return null;
        }).doThrow(new io.github.schware.archive.document.file.StorageException("disk gone"))
                .when(store).move(anyString(), anyString());

        assertThatThrownBy(() -> service.archive(OWNER_ID, UUID)).isInstanceOf(ReconcileRequiredException.class);

        assertThat(ContentsTestSupport.exists(".archive/" + PATH)).isTrue();
        assertThat(output).contains("OPERATION_FAILURE document archive rollback failed").contains(UUID);
        assertThat(output).doesNotContain("keep me");
    }
}
