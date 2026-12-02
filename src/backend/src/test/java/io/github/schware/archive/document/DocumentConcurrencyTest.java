package io.github.schware.archive.document;

import io.github.schware.archive.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 동시 수정과 저장 실패 구분 (STO-02, STO-07, T-18, T-22, TKIK001-D026).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class DocumentConcurrencyTest {

    static final long OWNER_ID = 1001L;
    static final String UUID = "cccc0000-0000-4000-8000-000000000022";
    static final String PATH = "private/1001/20261201-" + UUID + ".md";

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    DocumentService service;
    @MockitoSpyBean
    TransactionTemplate tx;

    @BeforeEach
    void seed() {
        reset(tx);
        jdbc.update("DELETE FROM audit_events");
        jdbc.update("DELETE FROM documents");
        jdbc.update("DELETE FROM users");
        ContentsTestSupport.clean();
        jdbc.update("INSERT INTO users (github_id, login, role, status, created_at, updated_at) "
                + "VALUES (?, 'u', 'ADMIN', 'ACTIVE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))", OWNER_ID);
        jdbc.update("INSERT INTO documents (uuid, file_path, owner_github_id, scope, title, type, version, created_at, "
                + "updated_at) VALUES (?, ?, ?, 'PRIVATE', 'v0', 'THOUGHT', 0, '2026-12-01 00:00:00', "
                + "'2026-12-01 00:00:00')", UUID, PATH, OWNER_ID);
        ContentsTestSupport.writeFile(PATH, UUID, OWNER_ID, "private", "v0", "thought", List.of(),
                Instant.parse("2026-12-01T00:00:00Z"), "v0 body");
    }

    private static RequestPostProcessor session() {
        return oauth2Login().oauth2User(new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")), Map.of("id", OWNER_ID, "login", "u"), "id"));
    }

    // ---- T-22 ----

    @Test
    void t22_concurrentUpdatesOfSameVersionOnlyOneWins() throws Exception {
        int writers = 6;
        ExecutorService pool = Executors.newFixedThreadPool(writers);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();
        for (int i = 0; i < writers; i++) {
            int n = i;
            results.add(pool.submit(() -> {
                start.await();
                try {
                    service.update(OWNER_ID, UUID, new DocumentInput("writer " + n, "thought", null, List.of(),
                            "body from writer " + n, 0L));
                    return "ok:" + n;
                } catch (VersionConflictException e) {
                    return "conflict";
                }
            }));
        }
        start.countDown();
        List<String> outcomes = new ArrayList<>();
        for (Future<String> f : results) {
            outcomes.add(f.get(60, TimeUnit.SECONDS));
        }
        pool.shutdown();

        List<String> winners = outcomes.stream().filter(o -> o.startsWith("ok:")).toList();
        assertThat(winners).hasSize(1);
        assertThat(outcomes).filteredOn("conflict"::equals).hasSize(writers - 1);

        String winner = winners.getFirst().substring(3);
        String file = ContentsTestSupport.read(PATH);
        assertThat(file).contains("body from writer " + winner).contains("title: \"writer " + winner + "\"");
        assertThat(jdbc.queryForObject("SELECT title FROM documents WHERE uuid = ?", String.class, UUID))
                .isEqualTo("writer " + winner);
        assertThat(jdbc.queryForObject("SELECT version FROM documents WHERE uuid = ?", Long.class, UUID)).isEqualTo(1L);
    }

    @Test
    void t22_staleVersionOverApiGets409() throws Exception {
        String body = "{\"title\":\"a\",\"type\":\"thought\",\"tags\":[],\"body\":\"x\",\"version\":0}";
        mvc.perform(put("/api/documents/" + UUID).with(session()).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mvc.perform(put("/api/documents/" + UUID).with(session()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("version_conflict"));
    }

    // ---- T-18 ----

    @Test
    void t18_fileSavedButDbFailedIsIndexDirty(CapturedOutput output) throws Exception {
        doThrow(new DataAccessResourceFailureException("db down")).when(tx).execute(any());

        mvc.perform(put("/api/documents/" + UUID).with(session()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"new title\",\"type\":\"thought\",\"tags\":[],\"body\":\"new body\",\"version\":0}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("index_dirty"));

        // 원본(파일)은 새 내용으로 보존, 인덱스는 옛 값 그대로
        assertThat(ContentsTestSupport.read(PATH)).contains("new body").contains("new title");
        assertThat(jdbc.queryForObject("SELECT title FROM documents WHERE uuid = ?", String.class, UUID))
                .isEqualTo("v0");
        assertThat(output).contains("INDEX_DIRTY document file written but index update failed uuid=" + UUID);
        assertThat(output).doesNotContain("new body").doesNotContain("new title");
    }

    @Test
    void t18_createWithDbFailureIsIndexDirtyToo() throws Exception {
        doThrow(new DataAccessResourceFailureException("db down")).when(tx).execute(any());

        mvc.perform(post("/api/documents").with(session()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"fresh\",\"type\":\"thought\",\"tags\":[],\"body\":\"b\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("index_dirty"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM documents", Integer.class)).isEqualTo(1);
    }

    @Test
    void invalidInputIsNotIndexDirty() throws Exception {
        mvc.perform(put("/api/documents/" + UUID).with(session()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"type\":\"thought\",\"version\":0}"))
                .andExpect(status().isBadRequest());
        assertThat(ContentsTestSupport.read(PATH)).contains("v0 body");
    }
}
