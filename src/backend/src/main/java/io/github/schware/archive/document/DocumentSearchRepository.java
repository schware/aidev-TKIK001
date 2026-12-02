package io.github.schware.archive.document;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Tag·검색 쿼리 (SRCH-01~03, TKIK001-D017, D024, D025).
 *
 * <p>범위 조건(소유자 또는 {@code scope = 'PUBLIC'})은 메서드마다 SQL 문장에 고정해 둔다. 호출하는 쪽이 범위를 빼먹을 수 없다.
 * SQL 문장은 고정된 조각만 이어 붙이고, 사용자 값(Tag, 검색식)은 모두 바인딩 변수로 넣는다.
 */
@Repository
public class DocumentSearchRepository {

    /** 목록 최대 개수 */
    public static final int LIMIT = 1000;

    private static final String OWNER_SCOPE = "owner_github_id = :owner";
    private static final String PUBLIC_SCOPE = "scope = 'PUBLIC'";
    /** Tag 전체 일치. {@code _}·{@code %}는 {@link Keywords#likePattern}이 이스케이프한다 (Tech §3.2) */
    private static final String TAG_CONDITION = " AND keywords LIKE :tagPattern ESCAPE '\\\\'";
    /** 제목·요약·Tag Full-text. 본문은 DB에 없다 (SRCH-03) */
    private static final String TEXT_CONDITION = " AND MATCH(title, summary, keywords) AGAINST(:query IN BOOLEAN MODE)";

    private final NamedParameterJdbcTemplate jdbc;

    /**
     * @param jdbc DB 접근
     */
    public DocumentSearchRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 소유자 문서의 id를 찾는다.
     *
     * @param ownerGithubId 소유자
     * @param tag           Tag 하나. null이면 Tag 조건 없음
     * @param booleanQuery  {@link SearchQuery#toBooleanQuery}의 결과. null이면 검색 조건 없음
     * @return 문서 내부 id, 고친 시각이 늦은 순서, 최대 {@value #LIMIT}개
     */
    public List<Long> findOwnedIds(long ownerGithubId, String tag, String booleanQuery) {
        return findIds(OWNER_SCOPE, new MapSqlParameterSource("owner", ownerGithubId), tag, booleanQuery);
    }

    /**
     * 공개 문서의 id를 찾는다. 비공개 문서는 조건에서 빠진다(T-10).
     *
     * @param tag          Tag 하나. null이면 Tag 조건 없음
     * @param booleanQuery 검색식. null이면 검색 조건 없음
     * @return 문서 내부 id, 고친 시각이 늦은 순서, 최대 {@value #LIMIT}개
     */
    public List<Long> findPublicIds(String tag, String booleanQuery) {
        return findIds(PUBLIC_SCOPE, new MapSqlParameterSource(), tag, booleanQuery);
    }

    /**
     * 소유자 문서들의 Tag 값(DB 표기)을 모두 가져온다. 개수 세기는 {@link TagCounts}가 한다.
     *
     * @param ownerGithubId 소유자
     * @return {@code keywords} 값 목록 (Tag 없는 문서는 빠짐). 먼저 만든 순서라 같은 Tag의 표기는 가장 오래된 문서 것을 쓴다
     */
    public List<String> ownedKeywords(long ownerGithubId) {
        return jdbc.queryForList("SELECT keywords FROM documents WHERE " + OWNER_SCOPE + " AND keywords IS NOT NULL"
                        + " ORDER BY created_at, id", new MapSqlParameterSource("owner", ownerGithubId), String.class);
    }

    /**
     * 공개 문서들의 Tag 값만 가져온다. 비공개 문서의 Tag는 세지 않는다(SRCH-02, T-10).
     *
     * @return {@code keywords} 값 목록
     */
    public List<String> publicKeywords() {
        return jdbc.queryForList("SELECT keywords FROM documents WHERE " + PUBLIC_SCOPE + " AND keywords IS NOT NULL"
                        + " ORDER BY created_at, id", new MapSqlParameterSource(), String.class);
    }

    private List<Long> findIds(String scope, MapSqlParameterSource params, String tag, String booleanQuery) {
        StringBuilder sql = new StringBuilder("SELECT id FROM documents WHERE ").append(scope);
        if (tag != null) {
            sql.append(TAG_CONDITION);
            params.addValue("tagPattern", Keywords.likePattern(tag));
        }
        if (booleanQuery != null) {
            sql.append(TEXT_CONDITION);
            params.addValue("query", booleanQuery);
        }
        sql.append(" ORDER BY updated_at DESC, id DESC LIMIT ").append(LIMIT);
        return jdbc.queryForList(sql.toString(), params, Long.class);
    }
}
