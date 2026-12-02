package io.github.schware.archive.document;

import io.github.schware.archive.TestcontainersConfiguration;
import io.github.schware.archive.history.GitRunner;
import org.junit.jupiter.api.BeforeEach;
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
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 문서 API가 Git 이력을 남기는지 (STO-01 6단계, TKIK001-D027, D028). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class DocumentGitTest {

    static final long OWNER_ID = 1001L;

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    GitRunner git;

    @BeforeEach
    void reset() throws Exception {
        jdbc.update("DELETE FROM audit_events");
        jdbc.update("DELETE FROM documents");
        jdbc.update("DELETE FROM users");
        ContentsTestSupport.clean(); // .git도 지운다. 앱이 다음 commit 때 다시 만든다
        jdbc.update("INSERT INTO users (github_id, login, role, status, created_at, updated_at) "
                + "VALUES (?, 'u', 'ADMIN', 'ACTIVE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))", OWNER_ID);
        git = new GitRunner("git", ContentsTestSupport.ROOT, Duration.ofSeconds(10),
                Files.createTempDirectory("git-home-test"));
    }

    private static RequestPostProcessor session() {
        return oauth2Login().oauth2User(new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")), Map.of("id", OWNER_ID, "login", "u"), "id"));
    }

    private List<String> subjects() {
        return git.run(List.of("log", "--format=%s")).stdout().lines().toList();
    }

    @Test
    void createPublishArchiveAreCommittedWithoutTitles() throws Exception {
        String res = mvc.perform(post("/api/documents").with(session()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Secret Title\",\"type\":\"thought\",\"tags\":[],\"body\":\"Secret Body\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String uuid = JsonMapper.builder().build().readTree(res).get("uuid").asString();

        mvc.perform(post("/api/documents/" + uuid + "/publish").with(session()).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"version\":0,\"confirm\":true}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/documents/" + uuid + "/archive").with(session()).with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(subjects()).containsExactly("archive " + uuid, "publish " + uuid, "create " + uuid, "init");
        String messages = git.run(List.of("log", "--format=%B")).stdout();
        assertThat(messages).doesNotContain("Secret");

        mvc.perform(get("/api/admin/history").with(session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.uncommittedFiles").value(0))
                .andExpect(jsonPath("$.lastFailure").doesNotExist());
    }

    @Test
    void historyApiIsOwnerOnly() throws Exception {
        mvc.perform(get("/api/admin/history")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/admin/history/commit").with(csrf())).andExpect(status().isUnauthorized());
    }
}
