package io.github.schware.archive.auth;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

/** 로그인 경로 rate limit (SEC-02, T-08, TKIK001-D030). DB 없이 돈다. */
@Tag("security")
class LoginRateLimitFilterTest {

    final AtomicLong now = new AtomicLong(Instant.parse("2026-12-02T00:00:00Z").toEpochMilli());
    final Clock clock = new Clock() {
        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(now.get());
        }
    };
    final LoginRateLimitFilter filter = new LoginRateLimitFilter(3, clock);

    /**
     * 서블릿 컨테이너처럼 요청을 만든다: {@code requestURI}는 원문, {@code servletPath}는 디코딩한 값.
     * (Tomcat에서 실제로 그렇게 되는지는 D031 증거의 curl 확인으로 본다.)
     */
    private static MockHttpServletRequest request(String uri) {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", uri);
        req.setServletPath(URLDecoder.decode(uri, StandardCharsets.UTF_8));
        return req;
    }

    private int call(String uri, String forwardedFor) throws Exception {
        MockHttpServletRequest req = request(uri);
        if (forwardedFor != null) {
            req.addHeader("X-Forwarded-For", forwardedFor);
        }
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        return res.getStatus();
    }

    @Test
    void t08_loginPathsShareOneLimitPerMinute() throws Exception {
        assertThat(call("/api/auth/oauth2/authorization/github", null)).isEqualTo(200);
        assertThat(call("/api/auth/login/oauth2/code/github", null)).isEqualTo(200);
        assertThat(call("/api/auth/oauth2/authorization/github", null)).isEqualTo(200);
        assertThat(call("/api/auth/oauth2/authorization/github", null)).isEqualTo(429);
    }

    @Test
    void t08_forgedForwardedForDoesNotBypass() throws Exception {
        for (int i = 0; i < 3; i++) {
            assertThat(call("/api/auth/oauth2/authorization/github", "10.0.0." + i)).isEqualTo(200);
        }
        assertThat(call("/api/auth/oauth2/authorization/github", "10.9.9.9")).isEqualTo(429);
    }

    @Test
    void t08_newWindowAllowsAgainAndRetryAfterIsSet() throws Exception {
        for (int i = 0; i < 3; i++) {
            call("/api/auth/oauth2/authorization/github", null);
        }
        now.addAndGet(20_000);
        MockHttpServletRequest req = request("/api/auth/oauth2/authorization/github");
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        assertThat(res.getStatus()).isEqualTo(429);
        assertThat(res.getHeader("Retry-After")).isEqualTo("40");
        assertThat(res.getContentAsString()).isEqualTo("{\"error\":\"too_many_requests\"}");

        now.addAndGet(40_000);
        assertThat(call("/api/auth/oauth2/authorization/github", null)).isEqualTo(200);
    }

    /** #21 W-1: 글자를 %-인코딩한 로그인 경로도 같은 제한에 들어간다. */
    @Test
    void t08_encodedLoginPathDoesNotBypass() throws Exception {
        assertThat(call("/api/%61uth/oauth2/authorization/github", null)).isEqualTo(200);
        assertThat(call("/api/auth/oauth2/%61uthorization/github", null)).isEqualTo(200);
        assertThat(call("/api/auth/%6Cogin/oauth2/code/github", null)).isEqualTo(200);
        assertThat(call("/api/%61uth/oauth2/authorization/github", null)).isEqualTo(429);
    }

    @Test
    void otherPathsAreNotLimited() throws Exception {
        for (int i = 0; i < 10; i++) {
            assertThat(call("/api/auth/me", null)).isEqualTo(200);
            assertThat(call("/api/public/documents", null)).isEqualTo(200);
            assertThat(call("/api/auth/logout", null)).isEqualTo(200);
        }
    }
}
