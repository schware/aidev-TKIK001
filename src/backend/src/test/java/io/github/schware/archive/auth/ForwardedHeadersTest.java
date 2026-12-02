package io.github.schware.archive.auth;

import io.github.schware.archive.TestcontainersConfiguration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.util.UriComponentsBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T-35: 클라이언트가 보낸 {@code Forwarded}·{@code X-Forwarded-*} 헤더를 믿지 않는다 (SEC-04, ARC-08).
 *
 * <p>Next.js는 rewrite할 때 클라이언트의 {@code X-Forwarded-*}가 있으면 그대로 넘긴다(Next.js 16.4.6
 * {@code base-server.js}, 2026-12-02 확인). Spring Boot는 {@code server.forward-headers-strategy: none}이라 무시해야 한다.
 */
@Tag("security")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class ForwardedHeadersTest {

    @Autowired
    MockMvc mvc;

    @Test
    void t35_forwardedHeadersDoNotChangeOAuthCallbackOrRedirects() throws Exception {
        MvcResult r = mvc.perform(get("/api/auth/oauth2/authorization/github")
                        .header("X-Forwarded-Host", "evil.example")
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Port", "9999")
                        .header("X-Forwarded-Prefix", "/evil")
                        .header("Forwarded", "host=evil.example;proto=https"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String location = r.getResponse().getHeader("Location");
        String redirectUri = UriComponentsBuilder.fromUriString(location).build().getQueryParams().getFirst("redirect_uri");
        assertThat(redirectUri).isEqualTo("http://localhost:3000/api/auth/login/oauth2/code/github");
        assertThat(location).doesNotContain("evil");
    }

    @Test
    void t35_loginDeniedRedirectStaysRelative() throws Exception {
        MvcResult r = mvc.perform(get("/api/auth/login/oauth2/code/github")
                        .param("code", "x").param("state", "y")
                        .header("X-Forwarded-Host", "evil.example")
                        .header("Forwarded", "host=evil.example"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        assertThat(r.getResponse().getHeader("Location")).isEqualTo("/?login=denied");
    }
}
