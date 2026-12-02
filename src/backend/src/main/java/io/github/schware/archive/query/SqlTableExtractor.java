package io.github.schware.archive.query;

import io.github.schware.archive.document.DocumentRules;
import io.github.schware.archive.document.Keywords;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.Statements;
import net.sf.jsqlparser.util.TablesNamesFinder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 쿼리에서 테이블·뷰 이름 후보를 뽑는다 (TKIK001-D017 답 1·2, D020).
 *
 * <ul>
 *   <li>JSqlParser로 해석한다. 서브쿼리, {@code WITH}, 쉼표 조인의 테이블을 뽑고 {@code WITH} 별칭은 뺀다.</li>
 *   <li>이름은 쿼리에 쓴 그대로({@code SCHEMA.TABLE} 포함) 둔다. 대괄호·큰따옴표·백틱은 벗긴다(MS-SQL {@code [dbo].[T]}).</li>
 *   <li>Tag 규칙(D017)에 맞지 않는 이름(예: Oracle {@code V$SESSION}, MS-SQL {@code #tmp})은 후보에서 뺀다.</li>
 *   <li>MS-SQL 스크립트의 {@code GO} 줄은 문장 구분으로 바꾼다.</li>
 *   <li>해석하지 못하면 빈 목록과 {@code parsed=false}를 돌려준다. 저장은 막지 않는다. 쿼리 원문은 log에 남기지 않는다.</li>
 * </ul>
 * 처리는 서버 안에서만 한다. 쿼리를 외부로 보내지 않는다(D017 결론 7).
 */
@Component
public class SqlTableExtractor {

    private static final Logger log = LoggerFactory.getLogger(SqlTableExtractor.class);

    /** 해석 시간 제한 (D020 결론 5). 넘으면 해석 실패로 본다. */
    static final long PARSE_TIMEOUT_MS = 3000;
    private static final Pattern GO_LINE = Pattern.compile("(?im)^\\s*GO\\s*;?\\s*$");
    private static final Pattern QUOTES = Pattern.compile("[\\[\\]\"`]");

    /**
     * 쿼리에서 테이블 이름 후보를 뽑는다.
     *
     * @param sql 쿼리. null·빈 값이면 빈 결과
     * @return 후보(대소문자 무시 이름순, 중복 없음)와 해석 성공 여부
     */
    public Result extract(String sql) {
        if (sql == null || sql.isBlank()) {
            return new Result(List.of(), true);
        }
        if (sql.length() > DocumentRules.MAX_FILE_BYTES) {
            log.warn("sql table extraction skipped reason=too_large");
            return new Result(List.of(), false);
        }
        String script = GO_LINE.matcher(sql).replaceAll(";");
        try {
            Statements statements = CCJSqlParserUtil.parseStatements(script, parser -> parser
                    .withSquareBracketQuotation(true)
                    .withTimeOut(PARSE_TIMEOUT_MS));
            Set<String> names = new HashSet<>();
            for (Statement st : statements) {
                names.addAll(new TablesNamesFinder<Void>().getTables(st));
            }
            return new Result(candidates(names), true);
        } catch (JSQLParserException | RuntimeException e) {
            log.warn("sql table extraction failed reason={}", e.getClass().getSimpleName());
            return new Result(List.of(), false);
        }
    }

    private static List<String> candidates(Set<String> names) {
        List<String> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String raw : names) {
            String name = QUOTES.matcher(raw).replaceAll("");
            if (Keywords.isValidTag(name) && seen.add(name.toLowerCase(Locale.ROOT))) {
                out.add(name);
            }
        }
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return List.copyOf(out);
    }

    /**
     * 뽑은 결과.
     *
     * @param tables 테이블·뷰 이름 후보 (Tag 규칙에 맞는 것만)
     * @param parsed 쿼리를 해석했으면 true. false면 후보가 비어 있다
     */
    public record Result(List<String> tables, boolean parsed) {
    }
}
