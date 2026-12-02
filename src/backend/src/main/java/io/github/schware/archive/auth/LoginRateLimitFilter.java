package io.github.schware.archive.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;

/**
 * 로그인 경로 요청 수 제한 (SEC-02, T-08, TKIK001-D030).
 *
 * <p>로그인 시작({@code /api/auth/oauth2/authorization/**})과 callback({@code /api/auth/login/**})을 합쳐
 * 1분에 {@code app.auth.login-rate-limit-per-minute}번(기본 30)까지 받고, 넘으면 429를 준다.
 *
 * <p><b>전체 기준</b>이다(IP별이 아니다). 브라우저 요청은 Next.js를 거쳐 오므로 Spring Boot가 보는 주소는 Next.js 하나이고,
 * Next.js는 클라이언트가 보낸 {@code X-Forwarded-For}를 그대로 넘겨 믿을 수 없다(D030 구현 조정). 로그인 시작마다 메모리 세션이
 * 생기므로(TKIK001-D014) 세션을 대량으로 만드는 것을 막는 것이 목적이다. IP별 제한은 리버스 프록시를 둘지 정하는 D11 뒤에 다시 본다.
 *
 * <p>메모리 안의 1분 고정 창으로 센다. 단일 인스턴스 전제다.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2)
public class LoginRateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(LoginRateLimitFilter.class);
    private static final long WINDOW_MS = 60_000L;

    private final int limitPerMinute;
    private final Clock clock;
    private long windowStart = -1;
    private int count;
    private boolean warned;

    /**
     * @param limitPerMinute 1분에 받을 로그인 경로 요청 수
     * @param clock          시계
     */
    public LoginRateLimitFilter(@Value("${app.auth.login-rate-limit-per-minute:30}") int limitPerMinute, Clock clock) {
        this.limitPerMinute = limitPerMinute;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return !(uri.startsWith(SecurityConfig.AUTHORIZATION_BASE_URI + "/") || uri.startsWith("/api/auth/login/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long retryAfterSeconds = acquire();
        if (retryAfterSeconds > 0) {
            response.setStatus(429);
            response.setHeader("Retry-After", Long.toString(retryAfterSeconds));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"error\":\"too_many_requests\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    /** @return 받으면 0, 넘었으면 다시 시도할 때까지 남은 초 */
    private synchronized long acquire() {
        long now = clock.millis();
        if (windowStart < 0 || now - windowStart >= WINDOW_MS) {
            windowStart = now;
            count = 0;
            warned = false;
        }
        if (count < limitPerMinute) {
            count++;
            return 0;
        }
        if (!warned) {
            warned = true;
            log.warn("login rate limit exceeded limitPerMinute={}", limitPerMinute);
        }
        return Math.max(1, (windowStart + WINDOW_MS - now + 999) / 1000);
    }
}
