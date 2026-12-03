package io.github.schware.archive.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * 요청마다 처리 결과를 INFO log 한 줄로 남긴다 (code-standards §1).
 *
 * <p>형식: {@code method=GET path=/api/system/ping status=200 durationMs=3}.
 * 쿼리 문자열, 헤더, 본문, 쿠키는 남기지 않는다(비밀값·개인정보 제외). {@code /actuator}는 남기지 않는다.
 *
 * <p>요청 번호(TKIK001-D034 결론 8): nginx가 만든 {@code X-Request-Id}(16진수 32자)를 log 문맥(MDC {@code requestId})에 넣어
 * 이 요청의 모든 log 줄에 붙인다({@code application.yml}의 {@code logging.pattern.level}). nginx가 클라이언트 값을 덮어쓰므로
 * 브라우저가 고를 수 없다. 헤더가 없거나 모양이 다르면(Next.js 서버가 직접 부른 요청 등) 새로 만든다.
 *
 * <p>Spring Security 필터보다 먼저 돌게 한다. 그래야 Security가 직접 끝내는 요청(로그인 시작·callback,
 * 로그아웃, 401·403 거부)도 log에 남는다. OAuth callback의 {@code code}·{@code state}는 쿼리 문자열이라 남지 않는다.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);
    /** 요청 번호 헤더 (nginx {@code $request_id}) */
    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    /** log 문맥(MDC) 이름 */
    public static final String MDC_KEY = "requestId";
    private static final Pattern REQUEST_ID = Pattern.compile("[0-9a-f]{32}");
    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/actuator");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        MDC.put(MDC_KEY, requestIdOf(request));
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
            MDC.remove(MDC_KEY);
        }
    }

    /**
     * 요청 번호를 정한다. nginx가 준 값이 16진수 32자면 그대로, 아니면 새로 만든다(log에 아무 글자나 들어가지 않게).
     *
     * @param request 요청
     * @return 16진수 32자
     */
    static String requestIdOf(HttpServletRequest request) {
        String given = request.getHeader(REQUEST_ID_HEADER);
        if (given != null && REQUEST_ID.matcher(given).matches()) {
            return given;
        }
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
