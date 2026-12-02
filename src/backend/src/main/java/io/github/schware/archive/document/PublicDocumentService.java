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

    /**
     * @param documents       문서 저장소
     * @param documentService 본문 읽기
     */
    public PublicDocumentService(DocumentRepository documents, DocumentService documentService) {
        this.documents = documents;
        this.documentService = documentService;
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
                doc.getTitle(), doc.getType().fileValue(), doc.getSummary(), doc.getKeywordList(), documentService.readBody(doc),
                doc.getCreatedAt(), doc.getUpdatedAt());
    }
}
