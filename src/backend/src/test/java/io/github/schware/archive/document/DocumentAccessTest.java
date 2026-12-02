package io.github.schware.archive.document;

import io.github.schware.archive.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 서버 인가: 소유자/비로그인 접근 행렬과 공개 문서 읽기 (T-01, T-07, T-09, AUTHZ-01~03, TKIK001-D016).
 *
 * <p>문서 생성 API는 D4에서 만든다. 테스트 데이터는 DB에 직접 넣는다.
 */
@Tag("security")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class DocumentAccessTest {

    static final long OWNER_ID = 1001L;
    static final long OTHER_ID = 2002L;

    /** 비공개. 공개 문서와 앞 8자리가 같고 더 먼저 만들었다 (비공개가 정식 id 계산에 끼지 않아야 한다) */
    static final String PRIVATE_UUID = "bbbbbbbb-1111-4000-8000-000000000001";
    static final String PRIVATE_TITLE = "Secret Plan Private";
    static final String PUBLIC_UUID = "bbbbbbbb-2222-4000-8000-000000000002";
    /** 공개. 앞 8자리가 겹치는 두 문서 중 먼저 만든 쪽 */
    static final String CLASH_FIRST_UUID = "cccccccc-1111-4000-8000-000000000003";
    static final String CLASH_LATER_UUID = "cccccccc-2222-4000-8000-000000000004";
    /** 다른 계정 소유의 비공개 문서 (소유자 조건 확인용) */
    static final String OTHER_UUID = "dddddddd-1111-4000-8000-000000000005";

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void seed() {
        jdbc.update("DELETE FROM audit_events");
        jdbc.update("DELETE FROM documents");
        jdbc.update("DELETE FROM users");
        ContentsTestSupport.clean();
        insertUser(OWNER_ID, "ACTIVE");
        insertDoc(PRIVATE_UUID, OWNER_ID, "PRIVATE", PRIVATE_TITLE, ",secret-tag,", "2026-12-01 00:00:00");
        insertDoc(PUBLIC_UUID, OWNER_ID, "PUBLIC", "AI Thinking Notes v2", ",ai,notes,", "2026-12-02 00:00:00");
        insertDoc(CLASH_FIRST_UUID, OWNER_ID, "PUBLIC", "생각 정리", null, "2026-12-01 00:00:00");
        insertDoc(CLASH_LATER_UUID, OWNER_ID, "PUBLIC", "Query Tuning", null, "2026-12-03 00:00:00");
    }

    private void insertUser(long githubId, String status) {
        jdbc.update("INSERT INTO users (github_id, login, role, status, created_at, updated_at) "
                + "VALUES (?, 'u', 'ADMIN', ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))", githubId, status);
    }

    private void insertDoc(String uuid, long owner, String scope, String title, String keywords, String createdAt) {
        String dir = scope.equals("PUBLIC") ? "public" : "private/" + owner;
        jdbc.update("INSERT INTO documents (uuid, file_path, owner_github_id, scope, title, type, summary, keywords, "
                        + "version, created_at, updated_at) VALUES (?, ?, ?, ?, ?, 'THOUGHT', ?, ?, 0, ?, ?)",
                uuid, dir + "/20261201-" + uuid + ".md", owner, scope, title, "summary of " + title, keywords,
                createdAt, createdAt);
        ContentsTestSupport.writeFile(dir + "/20261201-" + uuid + ".md", uuid, owner, scope.toLowerCase(), title,
                "thought", Keywords.fromDbValue(keywords), java.time.Instant.parse(createdAt.replace(' ', 'T') + "Z"),
                "body of " + title + "\n");
    }

    private static RequestPostProcessor session(long githubId) {
        return oauth2Login().oauth2User(new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")),
                Map.of("id", githubId, "login", "someone"),
                "id"));
    }

    // ---- T-01: 비로그인은 공개 문서 읽기 API 말고 모두 차단 ----

    @Test
    void t01_anonymousIsBlockedEverywhereExceptPublicRead() throws Exception {
        List<MockHttpServletRequestBuilder> blocked = List.of(
                get("/api/documents"),
                get("/api/documents/" + PRIVATE_UUID),
                get("/api/documents/" + PUBLIC_UUID),
                post("/api/documents"),
                put("/api/documents/" + PRIVATE_UUID),
                patch("/api/documents/" + PRIVATE_UUID + "/scope"),
                delete("/api/documents/" + PRIVATE_UUID),
                get("/api/search").param("q", "secret"),
                get("/api/tags"),
                post("/api/admin/reindex"),
                post("/api/documents/" + PRIVATE_UUID + "/archive"),
                post("/api/tools/sql-tables").contentType("application/json").content("{\"sql\":\"select 1\"}"),
                // 공개 경로라도 GET이 아니거나 하위 경로면 열지 않는다
                post("/api/public/documents/" + PUBLIC_UUID.substring(0, 8)),
                delete("/api/public/documents/" + PUBLIC_UUID.substring(0, 8)),
                // 목록 GET은 D024로 열렸다. 쓰기는 여전히 막힌다
                post("/api/public/documents"),
                post("/api/public/tags"),
                get("/api/documents/tags"),
                get("/api/public/documents/" + PUBLIC_UUID.substring(0, 8) + "/raw"));
        for (MockHttpServletRequestBuilder req : blocked) {
            // CSRF 토큰을 붙여도 로그인 확인에서 막혀야 한다(401)
            String body = mvc.perform(req.with(csrf()))
                    .andExpect(status().isUnauthorized())
                    .andReturn().getResponse().getContentAsString();
            assertThat(body).doesNotContain(PRIVATE_TITLE, "secret-tag");
        }
    }

    @Test
    void t01_anonymousCanReadPublicDocument() throws Exception {
        mvc.perform(get("/api/public/documents/bbbbbbbb"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("AI Thinking Notes v2"));
    }

    // ---- T-07: 공개 API는 PUBLIC만, 비공개 UUID에는 404, 비공개 흔적 없음 ----

    @Test
    void t07_publicReadReturnsOnlyAllowedFieldsAndCanonicalPath() throws Exception {
        String body = mvc.perform(get("/api/public/documents/bbbbbbbb"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("bbbbbbbb"))
                .andExpect(jsonPath("$.slug").value("ai-thinking-notes-v2"))
                .andExpect(jsonPath("$.path").value("/p/ai-thinking-notes-v2-bbbbbbbb"))
                .andExpect(jsonPath("$.type").value("thought"))
                .andExpect(jsonPath("$.tags[0]").value("ai"))
                .andExpect(jsonPath("$.body").value("body of AI Thinking Notes v2\n"))
                .andExpect(jsonPath("$.ownerGithubId").doesNotExist())
                .andExpect(jsonPath("$.scope").doesNotExist())
                .andExpect(jsonPath("$.filePath").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        // 같은 앞 8자리의 비공개 문서가 먼저 만들어졌어도 드러나지 않는다
        assertThat(body).doesNotContain(PRIVATE_UUID, PRIVATE_TITLE, "secret-tag", String.valueOf(OWNER_ID));
    }

    @Test
    void t07_privateAndMissingAndMalformedGetSame404() throws Exception {
        String privateFull = notFoundBody("/api/public/documents/" + PRIVATE_UUID);
        String missingFull = notFoundBody("/api/public/documents/eeeeeeee-0000-4000-8000-000000000009");
        String missingShort = notFoundBody("/api/public/documents/eeeeeeee");
        String malformed = notFoundBody("/api/public/documents/BBBBBBBB");

        assertThat(privateFull).isEqualTo(missingFull).isEqualTo(missingShort).isEqualTo(malformed)
                .isEqualTo("{\"error\":\"not_found\"}");
    }

    @Test
    void t07_loggedInOwnerAlsoGets404ForPrivateOnPublicApi() throws Exception {
        mvc.perform(get("/api/public/documents/" + PRIVATE_UUID).with(session(OWNER_ID)))
                .andExpect(status().isNotFound());
    }

    @Test
    void d016_shortIdClashGoesToEarliestAndLaterUsesFullUuid() throws Exception {
        mvc.perform(get("/api/public/documents/cccccccc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("cccccccc"))
                .andExpect(jsonPath("$.slug").value(""))
                .andExpect(jsonPath("$.path").value("/p/cccccccc"));
        mvc.perform(get("/api/public/documents/" + CLASH_LATER_UUID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(CLASH_LATER_UUID))
                .andExpect(jsonPath("$.path").value("/p/query-tuning-" + CLASH_LATER_UUID));
    }

    @Test
    void d016_fullUuidOfFirstDocumentPointsToShortCanonicalId() throws Exception {
        mvc.perform(get("/api/public/documents/" + PUBLIC_UUID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("bbbbbbbb"));
    }

    // ---- T-09: 비로그인·소유자가 아닌 계정은 비공개 UUID로 조회 못 함 ----

    @Test
    void t09_ownerCanReadOwnPrivateDocument() throws Exception {
        mvc.perform(get("/api/documents/" + PRIVATE_UUID).with(session(OWNER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value(PRIVATE_TITLE))
                .andExpect(jsonPath("$.scope").value("private"));
    }

    @Test
    void t09_anonymousCannotReadPrivateByUuid() throws Exception {
        mvc.perform(get("/api/documents/" + PRIVATE_UUID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void t09_nonOwnerSessionWithoutUserRowIsRejected() throws Exception {
        mvc.perform(get("/api/documents/" + PRIVATE_UUID).with(session(OTHER_ID)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void t09_evenAnotherActiveAccountCannotReadOwnersDocument() throws Exception {
        // AUTH-02로 생길 수 없는 상황이지만, 생겨도 소유자 조건이 막는지 본다(방어 한 겹 더)
        insertUser(OTHER_ID, "ACTIVE");
        insertDoc(OTHER_UUID, OTHER_ID, "PRIVATE", "Other Private", null, "2026-12-01 00:00:00");

        mvc.perform(get("/api/documents/" + PRIVATE_UUID).with(session(OTHER_ID)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/documents/" + OTHER_UUID).with(session(OWNER_ID)))
                .andExpect(status().isNotFound());
    }

    @Test
    void t09_disabledOwnerCannotReadOwnDocument() throws Exception {
        jdbc.update("UPDATE users SET status = 'DISABLED' WHERE github_id = ?", OWNER_ID);

        mvc.perform(get("/api/documents/" + PRIVATE_UUID).with(session(OWNER_ID)))
                .andExpect(status().isUnauthorized());
    }

    private String notFoundBody(String path) throws Exception {
        return mvc.perform(get(path))
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
    }
}
