package io.github.schware.archive.document;

import io.github.schware.archive.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.file.Files;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Re-index (IDX-01~06, T-23, T-24, T-25, TKIK001-D026, D029). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class ReindexTest {

    static final long OWNER_ID = 1001L;
    static final long OTHER_ID = 2002L;
    static final String A = "aaaa1111-0000-4000-8000-000000000001";
    static final String B = "bbbb2222-0000-4000-8000-000000000002";
    static final String C = "cccc3333-0000-4000-8000-000000000003";
    static final Instant T = Instant.parse("2026-12-01T00:00:00Z");

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    ReindexService reindex;
    @MockitoSpyBean
    DocumentLocks locks;

    @BeforeEach
    void reset() {
        jdbc.update("DELETE FROM audit_events");
        jdbc.update("DELETE FROM documents");
        jdbc.update("DELETE FROM users");
        ContentsTestSupport.clean();
        insertUser(OWNER_ID);
    }

    private void insertUser(long id) {
        jdbc.update("INSERT INTO users (github_id, login, role, status, created_at, updated_at) "
                + "VALUES (?, 'u', 'ADMIN', 'ACTIVE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))", id);
    }

    private static String priv(String uuid) {
        return "private/1001/20261201-" + uuid + ".md";
    }

    private static String pub(String uuid) {
        return "public/20261201-" + uuid + ".md";
    }

    private void file(String path, String uuid, String scope, String title, List<String> tags) {
        ContentsTestSupport.writeFile(path, uuid, OWNER_ID, scope, title, "query", tags, T, "body");
    }

    private void row(String uuid, String path, String scope, String title) {
        jdbc.update("INSERT INTO documents (uuid, file_path, owner_github_id, scope, title, type, version, created_at, "
                + "updated_at) VALUES (?, ?, ?, ?, ?, 'THOUGHT', 0, '2026-11-01 00:00:00', '2026-11-01 00:00:00')",
                uuid, path, OWNER_ID, scope, title);
    }

    private int rows() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM documents", Integer.class);
    }

    private static RequestPostProcessor session() {
        return oauth2Login().oauth2User(new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")), Map.of("id", OWNER_ID, "login", "u"), "id"));
    }

    // ---- T-25 ----

    @Test
    void t25_rebuildsIndexFromFilesWithScopeOwnerAndValueConversion() {
        file(priv(A), A, "private", "Private one", List.of("ORDER_ITEM"));
        file(pub(B), B, "public", "Public one", List.of("dbo.Orders", "sql-tuning"));

        ReindexReport r = reindex.run(OWNER_ID);

        assertThat(r.status()).isEqualTo("OK");
        assertThat(r.scanned()).isEqualTo(2);
        assertThat(r.added()).isEqualTo(2);
        assertThat(jdbc.queryForMap("SELECT scope, type, keywords, owner_github_id, file_path FROM documents WHERE uuid = ?", B))
                .containsEntry("scope", "PUBLIC").containsEntry("type", "QUERY")
                .containsEntry("keywords", ",dbo.Orders,sql-tuning,").containsEntry("owner_github_id", OWNER_ID)
                .containsEntry("file_path", pub(B));
        assertThat(jdbc.queryForObject("SELECT scope FROM documents WHERE uuid = ?", String.class, A)).isEqualTo("PRIVATE");
        // 사용자 행은 그대로 (IDX-04)
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT role FROM users WHERE github_id = ?", String.class, OWNER_ID)).isEqualTo("ADMIN");
    }

    @Test
    void d026_indexDirtyIsFixedByReindex() {
        row(A, priv(A), "PRIVATE", "old title in index");
        file(priv(A), A, "private", "new title in file", List.of());

        ReindexReport r = reindex.run(OWNER_ID);

        assertThat(r.updated()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT title FROM documents WHERE uuid = ?", String.class, A))
                .isEqualTo("new title in file");
        assertThat(reindex.run(OWNER_ID).updated()).isZero(); // 두 번째는 바뀐 것 없음
    }

    @Test
    void t25_ownerMismatchOrTeamScopeFailsValidationAndUserIsUntouched() throws Exception {
        file(pub(A), A, "public", "ok", List.of());
        ContentsTestSupport.writeFile("private/2002/20261201-" + B + ".md", B, OTHER_ID, "private", "other",
                "thought", List.of(), T, "x");
        String teamPath = pub(C);
        Files.writeString(ContentsTestSupport.ROOT.resolve(teamPath), """
                ---
                uuid: "%s"
                title: "team"
                type: "thought"
                scope: "team"
                owner_id: "1001"
                created_at: "2026-12-01T00:00:00Z"
                updated_at: "2026-12-01T00:00:00Z"
                ---
                x
                """.formatted(C));

        ReindexReport r = reindex.run(OWNER_ID);

        assertThat(r.status()).isEqualTo("FAILED");
        assertThat(r.errors()).extracting(ReindexReport.Problem::reason)
                .anySatisfy(s -> assertThat(s).contains("owner_id is not the owner"))
                .anySatisfy(s -> assertThat(s).containsIgnoringCase("team"));
        assertThat(rows()).isZero(); // 검사 실패면 아무것도 넣지 않는다
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class)).isEqualTo(1);
    }

    // ---- T-23 ----

    @Test
    void t23_validationFailureKeepsPreviousIndex() throws Exception {
        row(A, priv(A), "PRIVATE", "kept");
        file(priv(A), A, "private", "would change", List.of());
        Files.writeString(ContentsTestSupport.ROOT.resolve(pub(B)), "---\nbroken: [\n---\n");
        file("public/20261201-" + C + ".md", A, "public", "duplicate uuid in wrong file", List.of());

        ReindexReport r = reindex.run(OWNER_ID);

        assertThat(r.status()).isEqualTo("FAILED");
        assertThat(r.errors()).hasSizeGreaterThanOrEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT title FROM documents WHERE uuid = ?", String.class, A)).isEqualTo("kept");
        assertThat(rows()).isEqualTo(1);
        assertThat(r.toString()).doesNotContain("would change", "duplicate uuid in wrong file"); // 제목 없음
    }

    @Test
    void t23_pathScopeMismatchFails() {
        ContentsTestSupport.writeFile(pub(A), A, OWNER_ID, "private", "scope says private", "thought", List.of(), T, "x");
        ReindexReport r = reindex.run(OWNER_ID);
        assertThat(r.status()).isEqualTo("FAILED");
        assertThat(r.errors().getFirst().reason()).isEqualTo("path does not match scope or owner");
    }

    @Test
    void t23_runsUnderMaintenanceLock() {
        reindex.run(OWNER_ID);
        verify(locks).withMaintenance(any());
    }

    // ---- T-24 (D029: 파일 기준 교체) ----

    @Test
    void t24_indexRowWithoutFileIsRemovedAndReported() {
        row(A, priv(A), "PRIVATE", "file was deleted");
        file(pub(B), B, "public", "still here", List.of());

        ReindexReport r = reindex.run(OWNER_ID);

        assertThat(r.status()).isEqualTo("OK");
        assertThat(r.removed()).containsExactly(new ReindexReport.Removed(A, priv(A)));
        assertThat(jdbc.queryForList("SELECT uuid FROM documents", String.class)).containsExactly(B);
    }

    @Test
    void idx02_archiveTmpGitAndSymlinksAreNotIndexed() throws Exception {
        file(priv(A), A, "private", "active", List.of());
        Files.createDirectories(ContentsTestSupport.ROOT.resolve(".archive/private/1001"));
        ContentsTestSupport.writeFile(".archive/" + priv(B), B, OWNER_ID, "private", "archived", "thought", List.of(), T, "x");
        Files.writeString(ContentsTestSupport.ROOT.resolve("private/1001/.tmp-123.md"), "temp");

        ReindexReport r = reindex.run(OWNER_ID);
        assertThat(r.status()).isEqualTo("OK");
        assertThat(jdbc.queryForList("SELECT uuid FROM documents", String.class)).containsExactly(A);

        Files.createSymbolicLink(ContentsTestSupport.ROOT.resolve(pub(C)), ContentsTestSupport.ROOT.resolve(priv(A)));
        ReindexReport withLink = reindex.run(OWNER_ID);
        assertThat(withLink.status()).isEqualTo("FAILED");
        assertThat(withLink.errors().getFirst().reason()).isEqualTo("symlink is not allowed");
    }

    @Test
    void uuidOfAnotherOwnerFails() {
        insertUser(OTHER_ID);
        jdbc.update("INSERT INTO documents (uuid, file_path, owner_github_id, scope, title, type, version, created_at, "
                + "updated_at) VALUES (?, ?, ?, 'PRIVATE', 'x', 'THOUGHT', 0, NOW(), NOW())", A,
                "private/2002/20261201-" + A + ".md", OTHER_ID);
        file(priv(A), A, "private", "mine", List.of());

        ReindexReport r = reindex.run(OWNER_ID);
        assertThat(r.status()).isEqualTo("FAILED");
        assertThat(jdbc.queryForObject("SELECT owner_github_id FROM documents WHERE uuid = ?", Long.class, A))
                .isEqualTo(OTHER_ID);
    }

    // ---- API ----

    @Test
    void adminApiRunsReindexAndShowsStatus() throws Exception {
        file(pub(A), A, "public", "p", List.of());
        mvc.perform(post("/api/admin/reindex").with(session()).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OK"))
                .andExpect(jsonPath("$.added").value(1));
        mvc.perform(get("/api/admin/status").with(session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.indexedDocuments").value(1))
                .andExpect(jsonPath("$.lastReindex.status").value("OK"))
                .andExpect(jsonPath("$.git.available").value(true))
                .andExpect(jsonPath("$.schemaVersion").exists());
    }

    @Test
    void adminApiIsOwnerOnlyAndNeedsCsrf() throws Exception {
        mvc.perform(post("/api/admin/reindex").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/status")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/admin/reindex").with(session())).andExpect(status().isForbidden());
    }
}
