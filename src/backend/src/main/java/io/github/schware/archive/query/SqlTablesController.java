package io.github.schware.archive.query;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 쿼리의 테이블 이름 후보 API (TKIK001-D017 답 1, D020).
 *
 * <p>화면(D5)이 쿼리 문서 입력 중에 부른다. 후보만 돌려주고 아무것도 저장하지 않는다.
 * 로그인한 소유자만 쓴다({@code SecurityConfig}의 {@code /api/**} 규칙). POST라 CSRF 헤더가 필요하다.
 */
@RestController
@RequestMapping("/api/tools")
public class SqlTablesController {

    private final SqlTableExtractor extractor;

    /**
     * @param extractor 테이블 이름 추출
     */
    public SqlTablesController(SqlTableExtractor extractor) {
        this.extractor = extractor;
    }

    /**
     * 쿼리에서 테이블 이름 후보를 뽑는다.
     *
     * @param request {@code {"sql": "..."}}
     * @return {@code {"tables": [...], "parsed": true|false}}. 해석하지 못해도 200이고 후보가 비어 있다
     */
    @PostMapping("/sql-tables")
    public SqlTableExtractor.Result sqlTables(@RequestBody SqlRequest request) {
        return extractor.extract(request == null ? null : request.sql());
    }

    /**
     * @param sql 쿼리
     */
    public record SqlRequest(String sql) {
    }
}
