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
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tag 모아보기·Tag 검색·제목/요약 검색 (SRCH-01~03, T-10, T-28, TKIK001-D017, D024, D025).
 *
 * <p>목록·검색은 DB 인덱스만 읽으므로 파일은 만들지 않는다. 본문은 DB에 없다(SRCH-03).
 */
@Tag("security")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class DocumentSearchTest {

    static final long OWNER_ID = 1001L;
    static final long OTHER_ID = 2002L;

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void seed() {
        jdbc.update("DELETE FROM audit_events");
        jdbc.update("DELETE FROM documents");
        jdbc.update("DELETE FROM users");
        insertUser(OWNER_ID);
        insertUser(OTHER_ID);
        doc("a0000001", OWNER_ID, "PUBLIC", "Order tuning", "주문 쿼리 튜닝", ",ORDER_ITEM,sql-tuning,", "2026-12-01");
        doc("a0000002", OWNER_ID, "PUBLIC", "Orders view", "뷰 정리", ",dbo.Orders,", "2026-12-02");
        doc("a0000003", OWNER_ID, "PRIVATE", "Secret ORDERXITEM", "비밀 메모 튜닝", ",ORDERXITEM,secret-tag,order_item,", "2026-12-03");
        doc("a0000004", OWNER_ID, "PRIVATE", "생각 정리", "인덱스 추가 이유", ",생각,", "2026-12-04");
        doc("b0000001", OTHER_ID, "PUBLIC", "Other owner tuning", "다른 사람 튜닝", ",ORDER_ITEM,", "2026-12-05");
    }

    private void insertUser(long id) {
        jdbc.update("INSERT INTO users (github_id, login, role, status, created_at, updated_at) "
                + "VALUES (?, 'u', 'ADMIN', 'ACTIVE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))", id);
    }

    private void doc(String prefix, long owner, String scope, String title, String summary, String keywords,
                     String date) {
        String uuid = prefix + "-0000-4000-8000-000000000000";
        String dir = scope.equals("PUBLIC") ? "public" : "private/" + owner;
        jdbc.update("INSERT INTO documents (uuid, file_path, owner_github_id, scope, title, type, summary, keywords, "
                        + "version, created_at, updated_at) VALUES (?, ?, ?, ?, ?, 'QUERY', ?, ?, 0, ?, ?)",
                uuid, dir + "/20261201-" + uuid + ".md", owner, scope, title, summary, keywords,
                date + " 00:00:00", date + " 00:00:00");
    }

    private static RequestPostProcessor session(long githubId) {
        return oauth2Login().oauth2User(new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")), Map.of("id", githubId, "login", "u"), "id"));
    }

    // ---- 소유자 ----

    @Test
    void ownerTagSearchMatchesWholeTagOnlyIgnoringCase() throws Exception {
        // ORDER_ITEM: a0000001(ORDER_ITEM)과 a0000003(order_item, 대소문자만 다름). ORDERXITEM만 있는 문서는 아니다
        mvc.perform(get("/api/documents").param("tag", "ORDER_ITEM").with(session(OWNER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Order tuning", "Secret ORDERXITEM")));
        // 이스케이프하지 않으면 _가 한 글자 와일드카드가 되어 ORDERXITEM도 걸린다. 걸리지 않아야 한다
        jdbc.update("UPDATE documents SET keywords = ',ORDERXITEM,' WHERE uuid LIKE 'a0000003%'");
        mvc.perform(get("/api/documents").param("tag", "ORDER_ITEM").with(session(OWNER_ID)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Order tuning"));
        mvc.perform(get("/api/documents").param("tag", "dbo.Orders").with(session(OWNER_ID)))
                .andExpect(jsonPath("$[0].title").value("Orders view"));
    }

    @Test
    void ownerTextSearchRequiresAllWordsAndSeesPrivate() throws Exception {
        mvc.perform(get("/api/documents").param("q", "튜닝").with(session(OWNER_ID)))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Order tuning", "Secret ORDERXITEM")));
        mvc.perform(get("/api/documents").param("q", "주문 튜닝").with(session(OWNER_ID)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Order tuning"));
        mvc.perform(get("/api/documents").param("q", "인덱스 이유").with(session(OWNER_ID)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("생각 정리"));
        // Full-text는 대소문자를 구별하지 않는다: order_item Tag를 가진 문서도 나온다
        mvc.perform(get("/api/documents").param("q", "ORDER_ITEM").with(session(OWNER_ID)))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Order tuning", "Secret ORDERXITEM")));
    }

    @Test
    void searchDoesNotSeeOtherOwnersDocuments() throws Exception {
        mvc.perform(get("/api/documents").param("q", "tuning").with(session(OWNER_ID)))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Order tuning")));
        mvc.perform(get("/api/documents/tags").with(session(OWNER_ID)))
                .andExpect(jsonPath("$[?(@.tag == 'ORDER_ITEM')].count").value(2));
    }

    @Test
    void srch03_bodyIsNotSearched() throws Exception {
        // 본문은 DB에 없다. 제목·요약·Tag에 없는 단어는 나오지 않는다
        mvc.perform(get("/api/documents").param("q", "SELECT").with(session(OWNER_ID)))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void ownerTagCountsIgnoreCase() throws Exception {
        mvc.perform(get("/api/documents/tags").with(session(OWNER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tag").value("ORDER_ITEM"))
                .andExpect(jsonPath("$[0].count").value(2));
    }

    @Test
    void invalidSearchInputGets400() throws Exception {
        mvc.perform(get("/api/documents").param("q", "뷰").with(session(OWNER_ID)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("search words need at least 2 characters"));
        mvc.perform(get("/api/documents").param("q", "x".repeat(101)).with(session(OWNER_ID)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/documents").param("tag", "a..b").with(session(OWNER_ID)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/public/documents").param("q", "뷰")).andExpect(status().isBadRequest());
    }

    @Test
    void t28_archivedDocumentsAreNotListedOrCounted() throws Exception {
        // 보관은 인덱스 행을 지운다(STO-05). 행이 없으면 목록·검색·Tag 어디에도 없다
        jdbc.update("DELETE FROM documents WHERE uuid LIKE 'a0000001%'");
        mvc.perform(get("/api/documents").param("tag", "sql-tuning").with(session(OWNER_ID)))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/public/tags")).andExpect(jsonPath("$[?(@.tag == 'sql-tuning')]", hasSize(0)));
    }

    // ---- 비로그인 공개 (T-10) ----

    @Test
    void t10_publicListShowsOnlyPublicAndNoPrivateTraces() throws Exception {
        String body = mvc.perform(get("/api/public/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].title",
                        containsInAnyOrder("Order tuning", "Orders view", "Other owner tuning")))
                .andExpect(jsonPath("$[0].path").exists())
                .andExpect(jsonPath("$[0].body").doesNotExist())
                .andExpect(jsonPath("$[0].scope").doesNotExist())
                .andExpect(jsonPath("$[0].ownerGithubId").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("Secret", "ORDERXITEM", "secret-tag", "생각 정리", "a0000003", "a0000004",
                String.valueOf(OWNER_ID));
    }

    @Test
    void t10_publicSearchAndTagFilterNeverReturnPrivate() throws Exception {
        mvc.perform(get("/api/public/documents").param("q", "튜닝"))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Order tuning", "Other owner tuning")));
        mvc.perform(get("/api/public/documents").param("q", "비밀 메모")).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/public/documents").param("tag", "secret-tag")).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/public/documents").param("tag", "ORDERXITEM")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void t10_publicTagCountsIgnorePrivateDocuments() throws Exception {
        // ORDER_ITEM: 공개 a0000001 + 다른 소유자의 공개 b0000001 = 2. 비공개 a0000003(order_item)은 세지 않는다
        String body = mvc.perform(get("/api/public/tags"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.tag == 'ORDER_ITEM')].count").value(2))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("secret-tag", "ORDERXITEM", "생각");
    }

    @Test
    void publicListPathsUseCanonicalIds() throws Exception {
        mvc.perform(get("/api/public/documents").param("tag", "dbo.Orders"))
                .andExpect(jsonPath("$[0].id").value("a0000002"))
                .andExpect(jsonPath("$[0].path").value("/p/orders-view-a0000002"));
    }
}
