package io.github.schware.archive.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 요청마다 처리 결과를 INFO log 한 줄로 남긴다 (code-standards §1).
 *
 * <p>형식: {@code method=GET path=/api/system/ping status=200 durationMs=3}.
 * 쿼리 문자열, 헤더, 본문, 쿠키는 남기지 않는다(비밀값·개인정보 제외). {@code /actuator}는 남기지 않는다.
 *
 * <p>Spring Security 필터보다 먼저 돌게 한다. 그래야 Security가 직접 끝내는 요청(로그인 시작·callback,
 * 로그아웃, 401·403 거부)도 log에 남는다. OAuth callback의 {@code code}·{@code state}는 쿼리 문자열이라 남지 않는다.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/actuator");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            long durationMs = (System.nanoTime() - start) / 1_000_000;
            int status = response.getStatus();
            if (status >= 500) {
                log.error("method={} path={} status={} durationMs={}",
                        request.getMethod(), request.getRequestURI(), status, durationMs);
            } else {
                log.info("method={} path={} status={} durationMs={}",
                        request.getMethod(), request.getRequestURI(), status, durationMs);
            }
        }
    }
}
