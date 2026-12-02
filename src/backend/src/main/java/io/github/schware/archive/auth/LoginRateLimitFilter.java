package io.github.schware.archive.auth;

import io.github.schware.archive.common.web.RequestPaths;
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
 * 앱은 {@code X-Forwarded-For}를 믿지 않는다(D030 구현 조정, TKIK001-D031 결론 5). 로그인 시작마다 메모리 세션이
 * 생기므로(TKIK001-D014) 세션을 대량으로 만드는 것을 막는 것이 목적이다. IP별 제한(IP당 1분 20번)은 앞단 nginx가 한다(TKIK001-D031 결론 4).
 *
 * <p>경로는 디코딩·정규화된 값({@link RequestPaths})으로 비교한다. 인코딩한 경로로 제한을 피하지 못한다(#21 W-1).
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
        // 원문 URI가 아니라 디코딩·정규화된 경로로 비교한다(#21 W-1). 앞단 nginx도 같은 경로에 IP별 제한을 건다(D031).
        String path = RequestPaths.pathWithinApplication(request);
        return !(path.startsWith(SecurityConfig.AUTHORIZATION_BASE_URI + "/") || path.startsWith("/api/auth/login/"));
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
