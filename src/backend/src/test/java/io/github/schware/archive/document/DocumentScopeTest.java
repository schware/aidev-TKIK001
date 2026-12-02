package io.github.schware.archive.document;

import io.github.schware.archive.TestcontainersConfiguration;
import io.github.schware.archive.document.file.DocumentFileStore;
import io.github.schware.archive.document.file.FrontMatterCodec;
import io.github.schware.archive.document.file.StorageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 공개·공개 해제와 목록 (STO-03, STO-04, STO-06, T-11, T-12, T-20, TKIK001-D016). */
@Tag("security")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class DocumentScopeTest {

    static final long OWNER_ID = 1001L;
    static final long OTHER_ID = 2002L;
    static final String UUID = "bcde0000-0000-4000-8000-000000000012";
    static final String PRIVATE_PATH = "private/1001/20261201-" + UUID + ".md";
    static final String PUBLIC_PATH = "public/20261201-" + UUID + ".md";

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    DocumentService service;
    @MockitoSpyBean
    DocumentFileStore store;

    final FrontMatterCodec codec = new FrontMatterCodec();

    @BeforeEach
    void seed() {
        reset(store);
        jdbc.update("DELETE FROM audit_events");
        jdbc.update("DELETE FROM documents");
        jdbc.update("DELETE FROM users");
        ContentsTestSupport.clean();
        insertUser(OWNER_ID);
        jdbc.update("INSERT INTO documents (uuid, file_path, owner_github_id, scope, title, type, keywords, version, "
                + "created_at, updated_at) VALUES (?, ?, ?, 'PRIVATE', 'Query Notes', 'QUERY', ',ORDER_ITEM,', 0, "
                + "'2026-12-01 00:00:00', '2026-12-01 00:00:00')", UUID, PRIVATE_PATH, OWNER_ID);
        ContentsTestSupport.writeFile(PRIVATE_PATH, UUID, OWNER_ID, "private", "Query Notes", "query",
                List.of("ORDER_ITEM"), Instant.parse("2026-12-01T00:00:00Z"), "```sql\nSELECT 1\n```\n");
    }

    private void insertUser(long id) {
        jdbc.update("INSERT INTO users (github_id, login, role, status, created_at, updated_at) "
                + "VALUES (?, 'u', 'ADMIN', 'ACTIVE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))", id);
    }

    private static RequestPostProcessor session(long githubId) {
        return oauth2Login().oauth2User(new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")), Map.of("id", githubId, "login", "u"), "id"));
    }

    private org.springframework.test.web.servlet.ResultActions publish(RequestPostProcessor who, String body)
            throws Exception {
        return mvc.perform(post("/api/documents/" + UUID + "/publish").with(who).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    // ---- T-12 ----

    @Test
    void t12_publishMovesFileRewritesScopeAndAudits() throws Exception {
        publish(session(OWNER_ID), "{\"version\":0,\"confirm\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("public"))
                .andExpect(jsonPath("$.publicPath").value("/p/query-notes-bcde0000"))
                .andExpect(jsonPath("$.version").value(1));

        assertThat(ContentsTestSupport.exists(PRIVATE_PATH)).isFalse();
        var parsed = codec.read(ContentsTestSupport.read(PUBLIC_PATH));
        assertThat(parsed.frontMatter().scope()).isEqualTo("public");
        assertThat(parsed.frontMatter().createdAt()).isEqualTo(Instant.parse("2026-12-01T00:00:00Z"));
        assertThat(parsed.body()).isEqualTo("```sql\nSELECT 1\n```\n");
        assertThat(jdbc.queryForObject("SELECT file_path FROM documents WHERE uuid = ?", String.class, UUID))
                .isEqualTo(PUBLIC_PATH);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_events WHERE event_type = 'DOCUMENT_PUBLISHED'",
                Integer.class)).isEqualTo(1);

        mvc.perform(get("/api/public/documents/bcde0000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.body").value("```sql\nSELECT 1\n```\n"));
    }

    @Test
    void t12_publishWithoutConfirmIsRejected() throws Exception {
        publish(session(OWNER_ID), "{\"version\":0}").andExpect(status().isBadRequest());
        publish(session(OWNER_ID), "{\"version\":0,\"confirm\":false}").andExpect(status().isBadRequest());
        assertThat(ContentsTestSupport.exists(PRIVATE_PATH)).isTrue();
        mvc.perform(get("/api/public/documents/bcde0000")).andExpect(status().isNotFound());
    }

    @Test
    void t12_unpublishMovesBackAndPublicApiStopsServing() throws Exception {
        publish(session(OWNER_ID), "{\"version\":0,\"confirm\":true}").andExpect(status().isOk());

        mvc.perform(post("/api/documents/" + UUID + "/unpublish").with(session(OWNER_ID)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("private"))
                .andExpect(jsonPath("$.publicPath").doesNotExist());

        assertThat(ContentsTestSupport.exists(PUBLIC_PATH)).isFalse();
        assertThat(codec.read(ContentsTestSupport.read(PRIVATE_PATH)).frontMatter().scope()).isEqualTo("private");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_events WHERE event_type = 'DOCUMENT_UNPUBLISHED'",
                Integer.class)).isEqualTo(1);
        mvc.perform(get("/api/public/documents/bcde0000")).andExpect(status().isNotFound());
    }

    @Test
    void t12_otherAccountCannotPublishAndStaleVersionGets409() throws Exception {
        insertUser(OTHER_ID);
        publish(session(OTHER_ID), "{\"version\":0,\"confirm\":true}").andExpect(status().isNotFound());
        publish(session(OWNER_ID), "{\"version\":5,\"confirm\":true}").andExpect(status().isConflict());
        publish(session(OWNER_ID), "{\"confirm\":true}").andExpect(status().isBadRequest());
        assertThat(ContentsTestSupport.exists(PRIVATE_PATH)).isTrue();
    }

    // ---- T-11 ----

    @Test
    void t11_anonymousCannotChangeOrArchivePublicDocument() throws Exception {
        publish(session(OWNER_ID), "{\"version\":0,\"confirm\":true}").andExpect(status().isOk());

        mvc.perform(post("/api/documents/" + UUID + "/unpublish").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":1}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/documents/" + UUID + "/archive").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/documents/" + UUID).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"x\",\"type\":\"thought\",\"version\":1}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/public/documents/bcde0000").with(csrf())).andExpect(status().isUnauthorized());

        assertThat(ContentsTestSupport.exists(PUBLIC_PATH)).isTrue();
        mvc.perform(get("/api/public/documents/bcde0000")).andExpect(status().isOk());
    }

    // ---- T-20 ----

    @Test
    void t20_dbFailureRestoresOriginalFileAndPath() {
        doAnswer(inv -> {
            inv.callRealMethod();
            jdbc.update("DELETE FROM documents WHERE uuid = ?", UUID);
            return null;
        }).doCallRealMethod().when(store).move(anyString(), anyString());

        assertThatThrownBy(() -> service.changeScope(OWNER_ID, UUID, DocumentScope.PUBLIC, 0L))
                .isInstanceOf(DocumentNotFoundException.class);

        assertThat(ContentsTestSupport.exists(PUBLIC_PATH)).isFalse();
        assertThat(codec.read(ContentsTestSupport.read(PRIVATE_PATH)).frontMatter().scope()).isEqualTo("private");
    }

    @Test
    void t20_rollbackFailureIsReconcileRequired(CapturedOutput output) {
        doAnswer(inv -> {
            inv.callRealMethod();
            jdbc.update("DELETE FROM documents WHERE uuid = ?", UUID);
            return null;
        }).doThrow(new StorageException("disk gone")).when(store).move(anyString(), anyString());

        assertThatThrownBy(() -> service.changeScope(OWNER_ID, UUID, DocumentScope.PUBLIC, 0L))
                .isInstanceOf(ReconcileRequiredException.class);

        assertThat(output).contains("RECONCILE_REQUIRED document scope change failed").contains(UUID);
        assertThat(output).doesNotContain("SELECT 1");
    }

    @Test
    void t20_fileRewriteFailureAlsoRestores() {
        doThrow(new StorageException("write failed")).doCallRealMethod()
                .when(store).write(eq(PUBLIC_PATH), anyString(), any());

        assertThatThrownBy(() -> service.changeScope(OWNER_ID, UUID, DocumentScope.PUBLIC, 0L))
                .isInstanceOf(StorageException.class);

        assertThat(ContentsTestSupport.exists(PRIVATE_PATH)).isTrue();
        assertThat(jdbc.queryForObject("SELECT scope FROM documents WHERE uuid = ?", String.class, UUID))
                .isEqualTo("PRIVATE");
    }

    // ---- 목록 ----

    @Test
    void listShowsOnlyOwnActiveDocuments() throws Exception {
        insertUser(OTHER_ID);
        String otherUuid = "bcde0000-0000-4000-8000-000000000099";
        jdbc.update("INSERT INTO documents (uuid, file_path, owner_github_id, scope, title, type, version, created_at, "
                + "updated_at) VALUES (?, ?, ?, 'PRIVATE', 'Other', 'THOUGHT', 0, '2026-12-01 00:00:00', "
                + "'2026-12-01 00:00:00')", otherUuid, "private/2002/20261201-" + otherUuid + ".md", OTHER_ID);

        mvc.perform(get("/api/documents").with(session(OWNER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].uuid").value(UUID))
                .andExpect(jsonPath("$[0].type").value("query"))
                .andExpect(jsonPath("$[0].body").doesNotExist());

        mvc.perform(post("/api/documents/" + UUID + "/archive").with(session(OWNER_ID)).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/documents").with(session(OWNER_ID)))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/documents")).andExpect(status().isUnauthorized());
    }
}
