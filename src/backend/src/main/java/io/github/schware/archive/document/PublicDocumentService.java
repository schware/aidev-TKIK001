package io.github.schware.archive.document;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * 비로그인 방문자도 쓰는 공개 문서 읽기 (AUTHZ-03, TKIK001-D005, D016).
 *
 * <p>모든 조회에 {@code scope = PUBLIC} 조건을 DB 조회 단계에서 건다. 비공개 문서는 UUID를 알아도
 * 찾지 못하며, 호출하는 쪽은 없는 문서와 같은 404로 응답한다. 로그인 여부와 관계없이 같은 결과를 준다.
 */
@Service
@Transactional(readOnly = true)
public class PublicDocumentService {

    private final DocumentRepository documents;
    private final DocumentService documentService;
    private final DocumentSearchRepository search;
    private final DocumentTypeService types;

    /**
     * @param documents       문서 저장소
     * @param documentService 본문 읽기
     * @param search          Tag·검색 쿼리
     * @param types           유형 표시 이름 (TKIK001-D033 결론 8)
     */
    public PublicDocumentService(DocumentRepository documents, DocumentService documentService,
                                 DocumentSearchRepository search, DocumentTypeService types) {
        this.documents = documents;
        this.documentService = documentService;
        this.search = search;
        this.types = types;
    }

    /**
     * 공개 문서 목록 (비로그인, TKIK001-D024). Tag·검색어로 좁힐 수 있다. 본문은 주지 않는다.
     *
     * @param tag Tag 하나. null·빈 값이면 조건 없음
     * @param q   검색어. null·빈 값이면 조건 없음
     * @return 고친 시각이 늦은 순서, 최대 1,000개. 비공개 문서는 쿼리 조건에서 빠진다(T-10)
     * @throws io.github.schware.archive.common.value.InvalidFileValueException Tag·검색어가 규칙에 맞지 않을 때 (400)
     */
    public List<PublicListItem> list(String tag, String q) {
        String t = DocumentService.cleanTag(tag);
        String query = SearchQuery.toBooleanQuery(q);
        List<Document> docs = documentService.loadInOrder(search.findPublicIds(t, query));
        java.util.Map<String, String> names = types.displayNames();
        java.util.Map<String, Long> firstByPrefix = new java.util.HashMap<>();
        for (Document d : documents.findByScopeOrderByCreatedAtAscIdAsc(DocumentScope.PUBLIC)) {
            firstByPrefix.putIfAbsent(PublicDocumentKeys.shortIdOf(d.getUuid()), d.getId());
        }
        return docs.stream().map(d -> {
            String shortId = PublicDocumentKeys.shortIdOf(d.getUuid());
            String id = d.getId().equals(firstByPrefix.get(shortId)) ? shortId : d.getUuid();
            String slug = PublicDocumentKeys.slugOf(d.getTitle());
            return new PublicListItem(id, PublicDocumentKeys.pagePath(slug, id), d.getTitle(), d.getType(),
                    names.getOrDefault(d.getType(), d.getType()), d.getSummary(), d.getKeywordList(), d.getCreatedAt(), d.getUpdatedAt());
        }).toList();
    }

    /**
     * 공개 문서의 Tag별 문서 수 (비로그인 Tag 모아보기, TKIK001-D024). 비공개 문서의 Tag는 세지 않는다.
     *
     * @return 많은 순
     */
    public List<TagCounts.TagCount> tags() {
        return TagCounts.count(search.publicKeywords());
    }

    /**
     * id로 공개 문서를 찾는다.
     *
     * <p>짧은 id(8자리)는 앞부분이 같은 공개 문서 중 먼저 만든 문서를 가리킨다(D016 결론 5).
     * 전체 UUID는 그 문서를 그대로 가리킨다.
     *
     * @param id 요청 경로의 id
     * @return 공개 문서 정보. 형식이 틀렸거나, 비공개이거나, 없으면 빈 값
     * @throws io.github.schware.archive.document.file.StorageException 인덱스에는 있는데 파일을 읽지 못할 때 (500)
     */
    public Optional<PublicDocument> find(String id) {
        return PublicDocumentKeys.parse(id)
                .flatMap(key -> key.shortId()
                        ? documents.findByScopeAndUuidStartingWithOrderByCreatedAtAscIdAsc(DocumentScope.PUBLIC, key.value())
                                .stream().findFirst()
                        : documents.findByUuidAndScope(key.value(), DocumentScope.PUBLIC))
                .map(this::toPublic);
    }

    /**
     * 공개 문서의 정식 화면 주소를 돌려준다. 소유자 화면에서 공개 링크를 보여 줄 때 쓴다.
     *
     * @param uuid 문서 UUID
     * @return {@code /p/{slug}-{id}}. 공개가 아니거나 없으면 빈 값
     */
    public Optional<String> pagePathOf(String uuid) {
        return documents.findByUuidAndScope(uuid, DocumentScope.PUBLIC)
                .map(d -> PublicDocumentKeys.pagePath(PublicDocumentKeys.slugOf(d.getTitle()), canonicalId(d)));
    }

    /**
     * 문서의 정식 id를 정한다. 앞 8자리가 같은 공개 문서 중 가장 먼저 만든 문서면 8자리, 아니면 전체 UUID.
     *
     * @param doc 공개 문서
     * @return 정식 id
     */
    String canonicalId(Document doc) {
        String shortId = PublicDocumentKeys.shortIdOf(doc.getUuid());
        List<Document> same = documents.findByScopeAndUuidStartingWithOrderByCreatedAtAscIdAsc(
                DocumentScope.PUBLIC, shortId);
        boolean first = !same.isEmpty() && same.getFirst().getId().equals(doc.getId());
        return first ? shortId : doc.getUuid();
    }

    private PublicDocument toPublic(Document doc) {
        String id = canonicalId(doc);
        String slug = PublicDocumentKeys.slugOf(doc.getTitle());
        return new PublicDocument(id, slug, PublicDocumentKeys.pagePath(slug, id),
                doc.getTitle(), doc.getType(), types.displayNames().getOrDefault(doc.getType(), doc.getType()),
                doc.getSummary(), doc.getKeywordList(), documentService.readBody(doc),
                doc.getCreatedAt(), doc.getUpdatedAt());
    }
}
