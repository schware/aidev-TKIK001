package io.github.schware.archive.auth;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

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

    private int call(String uri, String forwardedFor) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", uri);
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
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/auth/oauth2/authorization/github");
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        assertThat(res.getStatus()).isEqualTo(429);
        assertThat(res.getHeader("Retry-After")).isEqualTo("40");
        assertThat(res.getContentAsString()).isEqualTo("{\"error\":\"too_many_requests\"}");

        now.addAndGet(40_000);
        assertThat(call("/api/auth/oauth2/authorization/github", null)).isEqualTo(200);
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
