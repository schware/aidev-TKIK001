package io.github.schware.archive.document;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * 문서 검색 인덱스 저장소 (DATA-02).
 *
 * <p>권한 조건(소유자, 공개 범위)은 메서드 이름에 넣어 DB 조회 단계에서 건다(SRCH-01, AUTHZ-02).
 * 결과를 받은 뒤 걸러 내는 메서드는 두지 않는다. 조건 없이 UUID만으로 찾는 메서드도 두지 않는다.
 */
public interface DocumentRepository extends JpaRepository<Document, Long> {

    /**
     * 소유자의 문서를 UUID로 찾는다. 공개 범위와 관계없다.
     *
     * @param uuid          문서 UUID (소문자 36자)
     * @param ownerGithubId 소유자 GitHub 숫자 ID
     * @return 그 소유자의 문서. 다른 소유자의 문서이거나 없으면 빈 값
     */
    Optional<Document> findByUuidAndOwnerGithubId(String uuid, Long ownerGithubId);

    /**
     * 소유자의 활성 문서 목록. 보관한 문서는 인덱스에 없으므로 나오지 않는다(STO-06).
     *
     * @param ownerGithubId 소유자 GitHub 숫자 ID
     * @return 고친 시각이 늦은 순서. 없으면 빈 목록
     */
    List<Document> findTop1000ByOwnerGithubIdOrderByUpdatedAtDescIdDesc(Long ownerGithubId);

    /**
     * 주어진 공개 범위의 문서를 UUID로 찾는다.
     *
     * @param uuid  문서 UUID (소문자 36자)
     * @param scope 공개 범위. 비로그인 경로에서는 항상 {@link DocumentScope#PUBLIC}
     * @return 그 범위의 문서. 범위가 다르거나 없으면 빈 값
     */
    Optional<Document> findByUuidAndScope(String uuid, DocumentScope scope);

    /**
     * UUID 앞부분이 같은 문서를 먼저 만든 순서로 돌려준다 (TKIK001-D016 결론 5).
     *
     * <p>LIKE 와일드카드는 Spring Data가 이스케이프한다. 호출하는 쪽도 16진수만 넘긴다.
     *
     * @param scope  공개 범위
     * @param prefix UUID 앞부분 (소문자 16진수)
     * @return {@code created_at}, {@code id} 오름차순 목록. 없으면 빈 목록
     */
    List<Document> findByScopeAndUuidStartingWithOrderByCreatedAtAscIdAsc(DocumentScope scope, String prefix);

    /**
     * 주어진 범위의 문서를 먼저 만든 순서로 모두 돌려준다. 공개 목록의 정식 id를 한 번에 계산할 때 쓴다.
     *
     * @param scope 공개 범위
     * @return {@code created_at}, {@code id} 오름차순
     */
    List<Document> findByScopeOrderByCreatedAtAscIdAsc(DocumentScope scope);

    /**
     * 소유자의 모든 인덱스 행 (Re-index 대조용).
     *
     * @param ownerGithubId 소유자
     * @return 행 목록
     */
    List<Document> findByOwnerGithubId(Long ownerGithubId);

    /**
     * 다른 소유자의 행으로 이 UUID가 있는지 본다 (Re-index 검사, IDX-04).
     *
     * @param uuid          문서 UUID
     * @param ownerGithubId 소유자
     * @return 다른 소유자의 행이 있으면 true
     */
    boolean existsByUuidAndOwnerGithubIdNot(String uuid, Long ownerGithubId);
}
