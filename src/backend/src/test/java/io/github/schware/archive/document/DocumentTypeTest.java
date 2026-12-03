package io.github.schware.archive.document;

import io.github.schware.archive.TestcontainersConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 문서 유형 공통코드 (TKIK001-D033): migration 기본값, 관리 API·권한, 사용 중지 규칙(R-4), Re-index 자동 등록(R-9),
 * 공개 응답의 표시 이름(R-8), DB 제약(R-5).
 */
@Tag("security")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class DocumentTypeTest {

    static final long OWNER_ID = 1001L;
    static final String A = "aaaa1111-0000-4000-8000-0000000000a1";
    static final String B = "bbbb2222-0000-4000-8000-0000000000b2";
    static final Instant T = Instant.parse("2026-12-01T00:00:00Z");
    static final String QUERY_TEMPLATE = "# Summary\n\n\n\n# Query\n\n```sql\n\n```\n";

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    ReindexService reindex;

    final ObjectMapper json = JsonMapper.builder().build();

    @BeforeEach
    void reset() {
        cleanUp();
        jdbc.update("INSERT INTO users (github_id, login, role, status, created_at, updated_at) "
                + "VALUES (?, 'u', 'ADMIN', 'ACTIVE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))", OWNER_ID);
    }

    /** 다른 테스트가 기본 4개만 있는 상태를 기대하므로 되돌린다. */
    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM audit_events");
        jdbc.update("DELETE FROM documents");
        jdbc.update("DELETE FROM users");
        jdbc.update("DELETE FROM document_types WHERE code NOT IN ('thought', 'design', 'decision', 'query')");
        jdbc.update("UPDATE document_types SET display_name = '생각', body_template = '', sort_order = 10, use_yn = 'Y' WHERE code = 'thought'");
        jdbc.update("UPDATE document_types SET display_name = '설계', body_template = '', sort_order = 20, use_yn = 'Y' WHERE code = 'design'");
        jdbc.update("UPDATE document_types SET display_name = '결정', body_template = '', sort_order = 30, use_yn = 'Y' WHERE code = 'decision'");
        jdbc.update("UPDATE document_types SET display_name = '쿼리', body_template = ?, sort_order = 40, use_yn = 'Y' WHERE code = 'query'",
                QUERY_TEMPLATE);
        ContentsTestSupport.clean();
    }

    private static RequestPostProcessor owner() {
        return oauth2Login().oauth2User(new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")), Map.of("id", OWNER_ID, "login", "u"), "id"));
    }

    private static RequestPostProcessor notAdmin() {
        return oauth2Login().oauth2User(new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")), Map.of("id", 3003L, "login", "x"), "id"));
    }

    private String body(Object o) throws Exception {
        return json.writeValueAsString(o);
    }

    private static Map<String, Object> type(String code, String name, String template, Integer order, String useYn) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code);
        m.put("displayName", name);
        m.put("bodyTemplate", template);
        m.put("sortOrder", order);
        m.put("useYn", useYn);
        return m;
    }

    private static Map<String, Object> doc(String title, String type) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", title);
        m.put("type", type);
        m.put("tags", List.of());
        m.put("body", "body");
        return m;
    }

    private JsonNode createType(Map<String, Object> t) throws Exception {
        String res = mvc.perform(post("/api/document-types").with(owner()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body(t)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(res);
    }

    private JsonNode createDoc(String type) throws Exception {
        String res = mvc.perform(post("/api/documents").with(owner()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body(doc("t", type))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(res);
    }

    private void setUse(String code, String useYn) {
        jdbc.update("UPDATE document_types SET use_yn = ? WHERE code = ?", useYn, code);
    }

    // ---- migration ----

    @Test
    void migrationSeedsFourTypesWithPreviousScreenValues() throws Exception {
        mvc.perform(get("/api/document-types").with(owner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].code").value("thought"))
                .andExpect(jsonPath("$[0].displayName").value("생각"))
                .andExpect(jsonPath("$[3].code").value("query"))
                .andExpect(jsonPath("$[3].displayName").value("쿼리"))
                .andExpect(jsonPath("$[3].bodyTemplate").value(QUERY_TEMPLATE))
                .andExpect(jsonPath("$[3].useYn").value("Y"));
    }

    // ---- 권한 (결론 7) ----

    @Test
    void anonymousCannotListOrChangeTypes() throws Exception {
        mvc.perform(get("/api/document-types")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/document-types").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body(type("x", "x", "", null, null)))).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM document_types", Integer.class)).isEqualTo(4);
    }

    /** 소유자가 아닌 로그인은 계정 상태 검사(AccountStatusFilter)에서 먼저 401로 끊긴다. 바뀌지 않는 것이 핵심이다. */
    @Test
    void nonAdminCannotChangeTypes() throws Exception {
        mvc.perform(post("/api/document-types").with(notAdmin()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body(type("x", "x", "", null, null)))).andExpect(status().is4xxClientError());
        mvc.perform(put("/api/document-types/thought").with(notAdmin()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body(type(null, "바뀜", "", 10, "N")))).andExpect(status().is4xxClientError());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM document_types", Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT use_yn FROM document_types WHERE code = 'thought'", String.class))
                .isEqualTo("Y");
    }

    @Test
    void changeWithoutCsrfIsRejected() throws Exception {
        mvc.perform(post("/api/document-types").with(owner()).contentType(MediaType.APPLICATION_JSON)
                .content(body(type("x", "x", "", null, null)))).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM document_types", Integer.class)).isEqualTo(4);
    }

    // ---- 추가·수정 (결론 1·2) ----

    @Test
    void ownerAddsTypeAtEndByDefault() throws Exception {
        JsonNode t = createType(type("meeting-note", "  회의 메모 ", "# 안건\r\n", null, null));
        assertThat(t.get("code").asText()).isEqualTo("meeting-note");
        assertThat(t.get("displayName").asText()).isEqualTo("회의 메모");
        assertThat(t.get("bodyTemplate").asText()).isEqualTo("# 안건\n");
        assertThat(t.get("sortOrder").asInt()).isEqualTo(50);
        assertThat(t.get("useYn").asText()).isEqualTo("Y");
    }

    @Test
    void duplicateCodeIsConflictEvenWhenNotInUse() throws Exception {
        setUse("design", "N");
        mvc.perform(post("/api/document-types").with(owner()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(type("design", "다른 설계", "", null, null))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("type_exists"));
    }

    @Test
    void invalidInputIsRejected() throws Exception {
        for (Map<String, Object> bad : List.of(
                type("Query2", "x", "", null, null),
                type("회의", "x", "", null, null),
                type("a_b", "x", "", null, null),
                type("ok-code", "   ", "", null, null),
                type("ok-code", "x".repeat(51), "", null, null),
                type("ok-code", "x", "", 10000, null),
                type("ok-code", "x", "", null, "y"))) {
            mvc.perform(post("/api/document-types").with(owner()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                            .content(body(bad)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("invalid_input"));
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM document_types", Integer.class)).isEqualTo(4);
    }

    @Test
    void updateChangesEverythingButCode() throws Exception {
        mvc.perform(put("/api/document-types/design").with(owner()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(type("renamed", "설계 노트", "# 틀", 5, "N"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("design"))
                .andExpect(jsonPath("$.displayName").value("설계 노트"))
                .andExpect(jsonPath("$.sortOrder").value(5))
                .andExpect(jsonPath("$.useYn").value("N"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM document_types WHERE code = 'renamed'", Integer.class)).isZero();
        // 되살리기 (결론 2)
        mvc.perform(put("/api/document-types/design").with(owner()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(type(null, "설계 노트", "# 틀", 5, "Y"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.useYn").value("Y"));
    }

    @Test
    void updateUnknownCodeIsNotFound() throws Exception {
        mvc.perform(put("/api/document-types/nothing").with(owner()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(type(null, "x", "", 10, "Y"))))
                .andExpect(status().isNotFound());
    }

    // ---- 문서 저장 (결론 2, R-4) ----

    @Test
    void newTypeIsUsableForDocumentsWithoutRedeploy() throws Exception {
        createType(type("meeting-note", "회의 메모", "", null, null));
        JsonNode d = createDoc("meeting-note");
        assertThat(d.get("type").asText()).isEqualTo("meeting-note");
        assertThat(jdbc.queryForObject("SELECT type FROM documents WHERE uuid = ?", String.class, d.get("uuid").asText()))
                .isEqualTo("meeting-note");
    }

    @Test
    void unregisteredTypeIsRejected() throws Exception {
        mvc.perform(post("/api/documents").with(owner()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(doc("t", "nothing"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("type is not registered"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM documents", Integer.class)).isZero();
    }

    @Test
    void typeNotInUseCannotBeChosenForNewDocument() throws Exception {
        setUse("decision", "N");
        mvc.perform(post("/api/documents").with(owner()).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(doc("t", "decision"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("type is not in use"));
    }

    @Test
    void documentOfTypeNotInUseCanBeEditedButNotMovedIntoIt() throws Exception {
        JsonNode kept = createDoc("decision");
        JsonNode other = createDoc("thought");
        setUse("decision", "N");

        Map<String, Object> same = doc("고친 제목", "decision");
        same.put("version", kept.get("version").asLong());
        mvc.perform(put("/api/documents/" + kept.get("uuid").asText()).with(owner()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body(same)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("decision"));

        Map<String, Object> move = doc("t", "decision");
        move.put("version", other.get("version").asLong());
        mvc.perform(put("/api/documents/" + other.get("uuid").asText()).with(owner()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body(move)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("type is not in use"));
    }

    // ---- Re-index (결론 6, R-9) ----

    @Test
    void reindexRegistersUnknownTypeAndReportsIt() {
        ContentsTestSupport.writeFile("private/1001/20261201-" + A + ".md", A, OWNER_ID, "private", "a", "retro",
                List.of(), T, "body");
        ContentsTestSupport.writeFile("private/1001/20261201-" + B + ".md", B, OWNER_ID, "private", "b", "query",
                List.of(), T, "body");

        ReindexReport r = reindex.run(OWNER_ID);

        assertThat(r.status()).isEqualTo("OK");
        assertThat(r.added()).isEqualTo(2);
        assertThat(r.registeredTypes()).containsExactly("retro");
        assertThat(jdbc.queryForMap("SELECT display_name, body_template, sort_order, use_yn FROM document_types "
                        + "WHERE code = 'retro'"))
                .containsEntry("display_name", "retro").containsEntry("body_template", "")
                .containsEntry("sort_order", 50).containsEntry("use_yn", "Y");
        assertThat(reindex.run(OWNER_ID).registeredTypes()).isEmpty(); // 두 번째는 등록할 것 없음
    }

    @Test
    void reindexDoesNotRegisterTypeWhenAnyFileFailsCheck() throws Exception {
        ContentsTestSupport.writeFile("private/1001/20261201-" + A + ".md", A, OWNER_ID, "private", "a", "retro",
                List.of(), T, "body");
        Files.writeString(ContentsTestSupport.ROOT.resolve("private/1001/20261201-" + B + ".md"), "not front matter");

        ReindexReport r = reindex.run(OWNER_ID);

        assertThat(r.status()).isEqualTo("FAILED");
        assertThat(r.registeredTypes()).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM document_types WHERE code = 'retro'", Integer.class)).isZero();
    }

    @Test
    void reindexRejectsBadlyShapedTypeCode() throws Exception {
        ContentsTestSupport.writeFile("private/1001/20261201-" + A + ".md", A, OWNER_ID, "private", "a", "retro",
                List.of(), T, "body");
        java.nio.file.Path p = ContentsTestSupport.ROOT.resolve("private/1001/20261201-" + A + ".md");
        Files.writeString(p, Files.readString(p).replace("\"retro\"", "\"Retro\""));

        ReindexReport r = reindex.run(OWNER_ID);

        assertThat(r.status()).isEqualTo("FAILED");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM document_types", Integer.class)).isEqualTo(4);
    }

    // ---- 공개 응답 (결론 8, R-8) ----

    @Test
    void publicResponsesCarryDisplayNameEvenWhenTypeNotInUse() throws Exception {
        createType(type("retro", "회고", "", null, null));
        JsonNode d = createDoc("retro");
        mvc.perform(post("/api/documents/" + d.get("uuid").asText() + "/publish").with(owner()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("version", d.get("version").asLong(), "confirm", true))))
                .andExpect(status().isOk());
        setUse("retro", "N");

        mvc.perform(get("/api/public/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("retro"))
                .andExpect(jsonPath("$[0].typeName").value("회고"));
        String id = d.get("uuid").asText().substring(0, 8);
        mvc.perform(get("/api/public/documents/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.typeName").value("회고"));
    }

    // ---- DB 제약 (결론 5, R-5) ----

    @Test
    void databaseRejectsBadCodeAndUnknownDocumentType() {
        assertThatThrownBy(() -> jdbc.update("INSERT INTO document_types (code, display_name, body_template, sort_order) "
                + "VALUES ('Upper', 'x', '', 1)")).isInstanceOf(Exception.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO documents (uuid, file_path, owner_github_id, scope, title, type, "
                + "version, created_at, updated_at) VALUES (?, 'private/1001/x.md', ?, 'PRIVATE', 't', 'QUERY', 0, NOW(), NOW())",
                A, OWNER_ID)).isInstanceOf(Exception.class);
        // 문서가 쓰는 유형은 DB도 지우지 못한다(FK). 앱에는 지우는 API가 없다(결론 2).
        jdbc.update("INSERT INTO documents (uuid, file_path, owner_github_id, scope, title, type, version, created_at, "
                + "updated_at) VALUES (?, 'private/1001/y.md', ?, 'PRIVATE', 't', 'query', 0, NOW(), NOW())", B, OWNER_ID);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM document_types WHERE code = 'query'"))
                .isInstanceOf(Exception.class);
    }
}
