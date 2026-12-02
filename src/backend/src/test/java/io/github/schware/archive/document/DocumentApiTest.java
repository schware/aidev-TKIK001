package io.github.schware.archive.document;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.github.schware.archive.TestcontainersConfiguration;
import io.github.schware.archive.document.file.FrontMatterCodec;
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

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 문서 생성·수정·보관 API (STO-01, STO-05, STO-06, DOC-01~07, ARC-05, T-09, T-17, T-28, TKIK001-D017).
 */
@Tag("security")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class DocumentApiTest {

    static final long OWNER_ID = 1001L;
    static final long OTHER_ID = 2002L;

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    final ObjectMapper json = JsonMapper.builder().build();
    final FrontMatterCodec codec = new FrontMatterCodec();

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

    private static RequestPostProcessor session(long githubId) {
        return oauth2Login().oauth2User(new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")), Map.of("id", githubId, "login", "u"), "id"));
    }

    private static Map<String, Object> input(String title, String type, List<String> tags, String body) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", title);
        m.put("type", type);
        m.put("summary", "고친 이유");
        m.put("tags", tags);
        m.put("body", body);
        return m;
    }

    private JsonNode create(Map<String, Object> body) throws Exception {
        String res = mvc.perform(post("/api/documents").with(session(OWNER_ID)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(res);
    }

    private String filePathOf(String uuid) {
        return jdbc.queryForObject("SELECT file_path FROM documents WHERE uuid = ?", String.class, uuid);
    }

    // ---- 생성 ----

    @Test
    void createWritesFileFirstThenIndexAndIgnoresServerOwnedFields() throws Exception {
        Map<String, Object> in = input("Order tuning", "query",
                List.of("ORDER_ITEM", "  sql  tuning ", "order_item", "dbo.Orders"),
                "# Query\n\n```sql\nSELECT * FROM ORDER_ITEM\n```\n");
        in.put("scope", "public");
        in.put("uuid", "00000000-0000-4000-8000-000000000000");
        in.put("ownerId", OTHER_ID);
        in.put("createdAt", "2000-01-01T00:00:00Z");

        JsonNode doc = create(in);
        String uuid = doc.get("uuid").asText();

        assertThat(uuid).isNotEqualTo("00000000-0000-4000-8000-000000000000");
        assertThat(doc.get("scope").asText()).isEqualTo("private");
        assertThat(doc.get("type").asText()).isEqualTo("query");
        assertThat(doc.get("version").asLong()).isZero();
        assertThat(json.convertValue(doc.get("tags"), List.class))
                .containsExactly("ORDER_ITEM", "sql-tuning", "dbo.Orders");

        String path = filePathOf(uuid);
        assertThat(path).matches("private/1001/\\d{8}-" + uuid + "\\.md");
        var parsed = codec.read(ContentsTestSupport.read(path));
        assertThat(parsed.frontMatter().scope()).isEqualTo("private");
        assertThat(parsed.frontMatter().ownerId()).isEqualTo("1001");
        assertThat(parsed.frontMatter().createdAt()).isAfter(Instant.parse("2026-01-01T00:00:00Z"));
        assertThat(parsed.body()).contains("```sql");
        assertThat(jdbc.queryForObject("SELECT keywords FROM documents WHERE uuid = ?", String.class, uuid))
                .isEqualTo(",ORDER_ITEM,sql-tuning,dbo.Orders,");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_events WHERE event_type = 'DOCUMENT_CREATED' "
                + "AND target_id = ?", Integer.class, uuid)).isEqualTo(1);

        mvc.perform(get("/api/documents/" + uuid).with(session(OWNER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.body").value("# Query\n\n```sql\nSELECT * FROM ORDER_ITEM\n```\n"));
    }

    @Test
    void createWithoutCsrfIsRejected() throws Exception {
        mvc.perform(post("/api/documents").with(session(OWNER_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(input("t", "thought", List.of(), ""))))
                .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM documents", Integer.class)).isZero();
    }

    @Test
    void t17_invalidInputIsRejectedAndNothingIsWritten() throws Exception {
        List<Map<String, Object>> bad = new ArrayList<>();
        bad.add(input("", "thought", List.of(), ""));
        bad.add(input("가".repeat(201), "thought", List.of(), ""));
        bad.add(input("a\u0007b", "thought", List.of(), ""));
        bad.add(input("t", "memo", List.of(), ""));
        bad.add(input("t", null, List.of(), ""));
        bad.add(input("t", "thought", List.of("a", "b", "c", "d", "e", "f", "g"), ""));
        bad.add(input("t", "thought", List.of("a..b"), ""));
        bad.add(input("t", "thought", List.of(".hidden"), ""));
        bad.add(input("t", "thought", List.of("a,b"), ""));
        Map<String, Object> longSummary = input("t", "thought", List.of(), "");
        longSummary.put("summary", "x".repeat(1001));
        bad.add(longSummary);
        bad.add(input("t", "thought", List.of(), "x".repeat(1024 * 1024)));

        for (Map<String, Object> b : bad) {
            mvc.perform(post("/api/documents").with(session(OWNER_ID)).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(b)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("invalid_input"));
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM documents", Integer.class)).isZero();
        assertThat(ContentsTestSupport.ROOT.resolve("private/1001")).doesNotExist();
    }

    @Test
    void sevenTagsMessageSaysAtMostSix() throws Exception {
        mvc.perform(post("/api/documents").with(session(OWNER_ID)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(input("t", "query",
                                List.of("A", "B", "C", "D", "E", "F", "G"), ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("keywords allow at most 6 tags"));
    }

    @Test
    void requestBodyOverTwoMibGets413() throws Exception {
        String huge = json.writeValueAsString(input("t", "thought", List.of(), "x".repeat(3 * 1024 * 1024)));
        mvc.perform(post("/api/documents").with(session(OWNER_ID)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(huge))
                .andExpect(status().isPayloadTooLarge());
    }

    // ---- 수정 ----

    @Test
    void updateChangesFileAndIndexButKeepsServerOwnedFields() throws Exception {
        JsonNode doc = create(input("first", "thought", List.of("a"), "v1"));
        String uuid = doc.get("uuid").asText();
        String path = filePathOf(uuid);

        Map<String, Object> change = input("second", "decision", List.of("b"), "v2");
        change.put("version", 0);
        change.put("scope", "public");
        mvc.perform(put("/api/documents/" + uuid).with(session(OWNER_ID)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(change)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("second"))
                .andExpect(jsonPath("$.scope").value("private"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.body").value("v2"));

        var parsed = codec.read(ContentsTestSupport.read(path));
        assertThat(parsed.frontMatter().title()).isEqualTo("second");
        assertThat(parsed.frontMatter().type()).isEqualTo("decision");
        assertThat(parsed.frontMatter().createdAt().toString()).isEqualTo(doc.get("createdAt").asText());
        assertThat(parsed.body()).isEqualTo("v2");
        assertThat(filePathOf(uuid)).isEqualTo(path);
    }

    @Test
    void staleVersionGets409AndFileIsUnchanged() throws Exception {
        String uuid = create(input("first", "thought", List.of(), "v1")).get("uuid").asText();
        Map<String, Object> change = input("second", "thought", List.of(), "v2");
        change.put("version", 0);
        mvc.perform(put("/api/documents/" + uuid).with(session(OWNER_ID)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(change)))
                .andExpect(status().isOk());

        change.put("body", "v3-stale");
        mvc.perform(put("/api/documents/" + uuid).with(session(OWNER_ID)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(change)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.currentVersion").value(1));
        assertThat(codec.read(ContentsTestSupport.read(filePathOf(uuid))).body()).isEqualTo("v2");

        change.remove("version");
        mvc.perform(put("/api/documents/" + uuid).with(session(OWNER_ID)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(change)))
                .andExpect(status().isBadRequest());
    }

    // ---- 보관 ----

    @Test
    void archiveMovesFileAndRemovesIndex() throws Exception {
        String uuid = create(input("t", "thought", List.of(), "x")).get("uuid").asText();
        String path = filePathOf(uuid);

        mvc.perform(post("/api/documents/" + uuid + "/archive").with(session(OWNER_ID)).with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(ContentsTestSupport.exists(path)).isFalse();
        assertThat(ContentsTestSupport.exists(".archive/" + path)).isTrue();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM documents WHERE uuid = ?", Integer.class, uuid)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_events WHERE event_type = 'DOCUMENT_ARCHIVED' "
                + "AND target_id = ?", Integer.class, uuid)).isEqualTo(1);
        mvc.perform(get("/api/documents/" + uuid).with(session(OWNER_ID))).andExpect(status().isNotFound());
        mvc.perform(post("/api/documents/" + uuid + "/archive").with(session(OWNER_ID)).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void t28_archivedPublicDocumentDisappearsFromPublicApi() throws Exception {
        String uuid = "abcdef12-0000-4000-8000-000000000001";
        String path = "public/20261201-" + uuid + ".md";
        jdbc.update("INSERT INTO documents (uuid, file_path, owner_github_id, scope, title, type, version, created_at, "
                + "updated_at) VALUES (?, ?, ?, 'PUBLIC', 'Pub', 'THOUGHT', 0, '2026-12-01 00:00:00', "
                + "'2026-12-01 00:00:00')", uuid, path, OWNER_ID);
        ContentsTestSupport.writeFile(path, uuid, OWNER_ID, "public", "Pub", "thought", List.of(),
                Instant.parse("2026-12-01T00:00:00Z"), "hello");
        mvc.perform(get("/api/public/documents/abcdef12")).andExpect(status().isOk())
                .andExpect(jsonPath("$.body").value("hello"));

        mvc.perform(post("/api/documents/" + uuid + "/archive").with(session(OWNER_ID)).with(csrf()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/public/documents/abcdef12")).andExpect(status().isNotFound());
        mvc.perform(get("/api/public/documents/" + uuid)).andExpect(status().isNotFound());
    }

    // ---- T-09: 다른 계정·비로그인은 수정·보관 못 함 ----

    @Test
    void t09_otherAccountAndAnonymousCannotUpdateOrArchive() throws Exception {
        String uuid = create(input("mine", "thought", List.of(), "secret body")).get("uuid").asText();
        String path = filePathOf(uuid);
        insertUser(OTHER_ID);
        Map<String, Object> change = input("hacked", "thought", List.of(), "hacked");
        change.put("version", 0);
        String body = json.writeValueAsString(change);

        mvc.perform(put("/api/documents/" + uuid).with(session(OTHER_ID)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/documents/" + uuid + "/archive").with(session(OTHER_ID)).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/documents/" + uuid).with(session(OTHER_ID)))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/documents/" + uuid).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/documents/" + uuid + "/archive").with(csrf()))
                .andExpect(status().isUnauthorized());

        assertThat(ContentsTestSupport.exists(path)).isTrue();
        assertThat(codec.read(ContentsTestSupport.read(path)).body()).isEqualTo("secret body");
        assertThat(jdbc.queryForObject("SELECT title FROM documents WHERE uuid = ?", String.class, uuid))
                .isEqualTo("mine");
    }

    @Test
    void disabledOwnerCannotCreate() throws Exception {
        jdbc.update("UPDATE users SET status = 'DISABLED' WHERE github_id = ?", OWNER_ID);
        mvc.perform(post("/api/documents").with(session(OWNER_ID)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(input("t", "thought", List.of(), ""))))
                .andExpect(status().isUnauthorized());
    }

    // ---- 테이블 이름 후보 API (D020) ----

    @Test
    void sqlTablesApiReturnsCandidates() throws Exception {
        mvc.perform(post("/api/tools/sql-tables").with(session(OWNER_ID)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sql\":\"SELECT * FROM [dbo].[Orders] o JOIN SALES.ORDER_ITEM i ON 1=1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parsed").value(true))
                .andExpect(jsonPath("$.tables[0]").value("dbo.Orders"))
                .andExpect(jsonPath("$.tables[1]").value("SALES.ORDER_ITEM"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM documents", Integer.class)).isZero();
    }
}
