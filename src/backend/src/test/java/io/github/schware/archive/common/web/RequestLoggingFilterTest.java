package io.github.schware.archive.common.web;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/** 요청 번호 (TKIK001-D034 결론 8). DB 없이 돈다. */
@Tag("security")
class RequestLoggingFilterTest {

    static final String NGINX_ID = "0123456789abcdef0123456789abcdef";

    final RequestLoggingFilter filter = new RequestLoggingFilter();

    /** 요청을 흘려 보내고, 처리 중에 log 문맥에 있던 요청 번호를 돌려준다. */
    private String idDuringRequest(String header) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/documents");
        if (header != null) {
            req.addHeader(RequestLoggingFilter.REQUEST_ID_HEADER, header);
        }
        AtomicReference<String> seen = new AtomicReference<>();
        filter.doFilter(req, new MockHttpServletResponse(), (rq, rs) -> seen.set(MDC.get(RequestLoggingFilter.MDC_KEY)));
        return seen.get();
    }

    @Test
    void nginxRequestIdIsUsedAsIs() throws Exception {
        assertThat(idDuringRequest(NGINX_ID)).isEqualTo(NGINX_ID);
    }

    @Test
    void missingOrMalformedIdIsReplacedWithNewHexId() throws Exception {
        for (String bad : new String[]{null, "", "abc", NGINX_ID.toUpperCase(), NGINX_ID + "0",
                "0123456789abcdef0123456789abcde\n", "x".repeat(32)}) {
            String id = idDuringRequest(bad);
            assertThat(id).matches("[0-9a-f]{32}").isNotEqualTo(bad);
        }
    }

    @Test
    void requestIdIsClearedAfterRequest() throws Exception {
        idDuringRequest(NGINX_ID);
        assertThat(MDC.get(RequestLoggingFilter.MDC_KEY)).isNull();
    }
}
