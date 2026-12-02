package io.github.schware.archive.common.web;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/** 요청 본문 크기 제한의 경로 비교 (DOC-06, #21 W-1, TKIK001-D031). DB 없이 돈다. */
@Tag("security")
class RequestSizeLimitFilterTest {

    final RequestSizeLimitFilter filter = new RequestSizeLimitFilter();

    /** 서블릿 컨테이너처럼 requestURI는 원문, servletPath는 디코딩한 값으로 큰 요청을 만든다. */
    private int postTooLarge(String uri) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", uri);
        req.setServletPath(URLDecoder.decode(uri, StandardCharsets.UTF_8));
        req.setContent(new byte[(int) RequestSizeLimitFilter.MAX_BODY_BYTES + 1]);
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        return res.getStatus();
    }

    @Test
    void apiPathOverLimitGets413() throws Exception {
        assertThat(postTooLarge("/api/documents")).isEqualTo(413);
    }

    @Test
    void encodedApiPathOverLimitAlsoGets413() throws Exception {
        assertThat(postTooLarge("/%61pi/documents")).isEqualTo(413);
    }

    @Test
    void nonApiPathIsNotChecked() throws Exception {
        assertThat(postTooLarge("/actuator/health")).isEqualTo(200);
    }
}
