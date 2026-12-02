package io.github.schware.archive.auth;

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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.Map;

import static io.github.schware.archive.auth.AuthTestSupport.OWNER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 세션·CSRF·리디렉션·요청마다 상태 재검증 (T-03, T-05, T-06, AUTH-04, AUTH-08, SEC-03, SEC-04). */
@Tag("security")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class SecurityTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void reset() {
        AuthTestSupport.resetUsers(jdbc);
    }

    /** 소유자로 로그인한 세션을 흉내 낸다. principal 이름은 GitHub 숫자 ID다. */
    private static RequestPostProcessor ownerSession() {
        return oauth2Login().oauth2User(new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")),
                Map.of("id", OWNER_ID, "login", "owner"),
                "id"));
    }

    @Test
    void anonymousMeSaysNotAuthenticatedAndIssuesCsrfCookie() throws Exception {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(false))
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andExpect(cookie().httpOnly("XSRF-TOKEN", false));
    }

    @Test
    void t06_requestParametersDoNotGrantLoginOrAdmin() throws Exception {
        AuthTestSupport.insertUser(jdbc, OWNER_ID, "ACTIVE");

        mvc.perform(get("/api/auth/me")
                        .param("githubId", String.valueOf(OWNER_ID))
                        .param("role", "ADMIN")
                        .param("authenticated", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(false))
                .andExpect(jsonPath("$.role").doesNotExist());
        assertThat(AuthTestSupport.countUsers(jdbc)).isEqualTo(1);
    }

    @Test
    void anonymousRequestToProtectedApiGets401NotLoginRedirect() throws Exception {
        mvc.perform(get("/api/documents"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"));
    }

    @Test
    void activeOwnerSessionIsAuthenticated() throws Exception {
        AuthTestSupport.insertUser(jdbc, OWNER_ID, "ACTIVE");

        mvc.perform(get("/api/auth/me").with(ownerSession()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.githubId").value(String.valueOf(OWNER_ID)))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void t03_disabledOwnerWithExistingSessionIsRejected() throws Exception {
        AuthTestSupport.insertUser(jdbc, OWNER_ID, "DISABLED");

        mvc.perform(get("/api/auth/me").with(ownerSession()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("account_inactive"));
        mvc.perform(get("/api/documents").with(ownerSession()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void t03_sessionOfDeletedUserIsRejected() throws Exception {
        mvc.perform(get("/api/auth/me").with(ownerSession()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void t05_logoutWithoutCsrfHeaderIsRejected() throws Exception {
        AuthTestSupport.insertUser(jdbc, OWNER_ID, "ACTIVE");

        mvc.perform(post("/api/auth/logout").with(ownerSession()))
                .andExpect(status().isForbidden());
    }

    @Test
    void t05_logoutWithWrongCsrfHeaderIsRejected() throws Exception {
        AuthTestSupport.insertUser(jdbc, OWNER_ID, "ACTIVE");

        mvc.perform(post("/api/auth/logout").with(ownerSession()).with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutWithCsrfSucceeds() throws Exception {
        AuthTestSupport.insertUser(jdbc, OWNER_ID, "ACTIVE");

        mvc.perform(post("/api/auth/logout").with(ownerSession()).with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    void t05_loginStartUsesConfiguredCallbackAndIgnoresRedirectParameter() throws Exception {
        MvcResult result = mvc.perform(get("/api/auth/oauth2/authorization/github")
                        .param("redirect_uri", "http://evil.example/steal")
                        .param("continue", "http://evil.example/"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String location = result.getResponse().getHeader("Location");
        assertThat(location).startsWith("https://github.com/login/oauth/authorize");
        String redirectUri = UriComponentsBuilder.fromUriString(location).build()
                .getQueryParams().getFirst("redirect_uri");
        assertThat(redirectUri).isEqualTo("http://localhost:3000/api/auth/login/oauth2/code/github");
        assertThat(location).doesNotContain("evil.example");
    }

    @Test
    void t05_callbackWithoutStartedLoginGoesToFixedDeniedPage() throws Exception {
        mvc.perform(get("/api/auth/login/oauth2/code/github")
                        .param("code", "fake")
                        .param("state", "fake"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/?login=denied"));
    }
}
