package io.github.schware.archive.common.web;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 필터가 경로를 비교할 때 쓰는 값 (독립 AI 검토 #21 W-1, TKIK001-D031 결론 4).
 *
 * <p>{@code getRequestURI()}는 브라우저가 보낸 원문이라 {@code /api/%61uth/...}처럼 글자를 인코딩하면 문자열 비교를 피한다.
 * 반면 Spring MVC·Spring Security는 디코딩한 경로로 요청을 처리한다. 그래서 필터도 서블릿 컨테이너가 디코딩·정규화한
 * {@code servletPath + pathInfo}로 비교한다(Servlet 명세의 URI 경로 정규화).
 */
public final class RequestPaths {

    private RequestPaths() {
    }

    /**
     * 애플리케이션 안의 경로를 디코딩·정규화된 값으로 돌려준다.
     *
     * @param request 요청
     * @return 예) {@code /api/auth/oauth2/authorization/github}. 컨텍스트 경로는 빠진다.
     */
    public static String pathWithinApplication(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        String pathInfo = request.getPathInfo();
        return (servletPath == null ? "" : servletPath) + (pathInfo == null ? "" : pathInfo);
    }
}
