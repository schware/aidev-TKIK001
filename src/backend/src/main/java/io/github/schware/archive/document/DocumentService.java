package io.github.schware.archive.document;

import io.github.schware.archive.audit.AuditEvent;
import io.github.schware.archive.audit.AuditEventRepository;
import io.github.schware.archive.audit.AuditEventType;
import io.github.schware.archive.audit.AuditTargetType;
import io.github.schware.archive.common.value.InvalidFileValueException;
import io.github.schware.archive.document.file.DocumentFileStore;
import io.github.schware.archive.document.file.FrontMatter;
import io.github.schware.archive.document.file.FrontMatterCodec;
import io.github.schware.archive.document.file.StorageException;
import io.github.schware.archive.history.DocumentHistory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * 소유자 문서의 생성·수정·보관·읽기 (STO-01, STO-05, STO-06, DOC-01~07, AUTHZ-02, TKIK001-D017, D018, D019, D033).
 *
 * <p>순서 (File-first, STO-01):
 * <ol>
 *   <li>입력 검사·다듬기 (DOC-04, DOC-05). 유형은 표에 있고 쓸 수 있는지 본다(D033)</li>
 *   <li>서버 값(UUID, 소유자, 공개 범위, 만든 시각) 정하기 (DOC-03)</li>
 *   <li>문서 잠금 → 임시 파일 쓰기 → 다시 읽어 검사 → 원자적 이동</li>
 *   <li>DB 인덱스와 감사 이벤트를 한 트랜잭션으로 저장</li>
 *   <li>Git에 commit ({@link DocumentHistory}, TKIK001-D027·D028). commit 실패는 저장 실패가 아니다</li>
 * </ol>
 * 파일은 썼는데 DB가 실패하면 ERROR log {@code INDEX_DIRTY}를 남기고
 * {@link IndexDirtyException}(500 {@code index_dirty})을 던진다. 상태를 따로 저장하지 않고 Re-index(D9)로 고친다(TKIK001-D026).
 * 같은 문서의 쓰기는 {@link DocumentLocks}로 한 번에 하나만 한다(STO-07).
 *
 * <p>모든 조회는 소유자 조건을 DB에 건다. 다른 소유자의 문서는 없는 문서와 같다(404).
 */
@Service
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);
    private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    private final DocumentRepository documents;
    private final DocumentSearchRepository search;
    private final AuditEventRepository audits;
    private final DocumentFileStore store;
    private final FrontMatterCodec codec;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final DocumentLocks locks;
    private final DocumentHistory history;
    private final DocumentTypeService types;

    /**
     * @param documents 문서 인덱스 저장소
     * @param search    Tag·검색 쿼리
     * @param audits    감사 이벤트 저장소
     * @param store     문서 파일 저장소
     * @param codec     Front Matter 읽기·쓰기
     * @param tx        DB 트랜잭션
     * @param clock     시계 (UTC)
     * @param locks     문서 쓰기 잠금
     * @param history   변경 이력 (Git commit)
     * @param types     문서 유형 공통코드 (TKIK001-D033)
     */
    public DocumentService(DocumentRepository documents, DocumentSearchRepository search,
                           AuditEventRepository audits, DocumentFileStore store,
                           FrontMatterCodec codec, TransactionTemplate tx, Clock clock,
                           DocumentLocks locks, DocumentHistory history, DocumentTypeService types) {
        this.documents = documents;
        this.search = search;
        this.audits = audits;
        this.store = store;
        this.codec = codec;
        this.tx = tx;
        this.clock = clock;
        this.locks = locks;
        this.history = history;
        this.types = types;
    }

    /**
     * 새 문서를 만든다. 공개 범위는 항상 비공개다(ARC-05).
     *
     * @param ownerId 로그인한 소유자 GitHub ID
     * @param input   입력
     * @return 만든 문서 (본문 포함)
     * @throws InvalidFileValueException 입력이 규칙에 맞지 않을 때 (400)
     * @throws StorageException          파일을 쓰지 못했을 때 (500)
     */
    public DocumentView create(long ownerId, DocumentInput input) {
        Clean in = clean(input);
        types.checkSelectable(in.type, null);
        String uuid = UUID.randomUUID().toString();
        Instant now = now();
        String path = "private/" + OwnerIds.toFileValue(ownerId) + "/" + FILE_DATE.format(now) + "-" + uuid + ".md";
        FrontMatter fm = new FrontMatter(uuid, in.title, in.type, DocumentScope.PRIVATE.fileValue(),
                OwnerIds.toFileValue(ownerId), in.summary, in.tags, now, now);
        return withLock(uuid, () -> {
            writeFile(path, fm, in.body);
            Document saved = indexAfterFileWrite(uuid, () -> {
                Document d = documents.saveAndFlush(new Document(uuid, path, ownerId, DocumentScope.PRIVATE,
                        in.title, in.type, in.summary, Keywords.toDbValue(in.tags), now));
                audits.save(new AuditEvent(AuditEventType.DOCUMENT_CREATED, ownerId, AuditTargetType.DOCUMENT, uuid, now));
                return d;
            });
            log.info("document created uuid={} type={}", uuid, in.type);
            history.commit(DocumentHistory.Action.CREATE, uuid);
            return DocumentView.of(saved, in.body);
        });
    }

    /**
     * 소유자 문서를 고친다. 제목·유형·요약·Tag·본문만 바뀐다(DOC-03).
     *
     * @param ownerId 로그인한 소유자 GitHub ID
     * @param uuid    문서 UUID
     * @param input   입력. {@code version}은 마지막으로 읽은 버전이어야 한다(STO-07)
     * @return 고친 문서 (본문 포함, 새 버전)
     * @throws DocumentNotFoundException 없거나 다른 소유자의 문서 (404)
     * @throws VersionConflictException  버전이 다를 때 (409)
     * @throws InvalidFileValueException 입력이 규칙에 맞지 않을 때 (400)
     * @throws StorageException          파일을 쓰지 못했을 때 (500)
     */
    public DocumentView update(long ownerId, String uuid, DocumentInput input) {
        Clean in = clean(input);
        if (input.version() == null) {
            throw new InvalidFileValueException("version is required");
        }
        return withLock(uuid, () -> {
            Document current = findOwned(ownerId, uuid);
            if (!current.getVersion().equals(input.version())) {
                throw new VersionConflictException(current.getVersion());
            }
            // 사용 중지 유형은 지금 유형 그대로일 때만 허용한다(D033 결론 2, 검토 R-4).
            types.checkSelectable(in.type, current.getType());
            Instant now = now();
            FrontMatter fm = new FrontMatter(uuid, in.title, in.type, current.getScope().fileValue(),
                    OwnerIds.toFileValue(ownerId), in.summary, in.tags, current.getCreatedAt(), now);
            writeFile(current.getFilePath(), fm, in.body);
            Document saved = indexAfterFileWrite(uuid, () -> {
                Document d = documents.findByUuidAndOwnerGithubId(uuid, ownerId)
                        .orElseThrow(DocumentNotFoundException::new);
                d.edit(in.title, in.type, in.summary, Keywords.toDbValue(in.tags), now);
                Document flushed = documents.saveAndFlush(d);
                audits.save(new AuditEvent(AuditEventType.DOCUMENT_UPDATED, ownerId, AuditTargetType.DOCUMENT, uuid, now));
                return flushed;
            });
            log.info("document updated uuid={} version={}", uuid, saved.getVersion());
            history.commit(DocumentHistory.Action.UPDATE, uuid);
            return DocumentView.of(saved, in.body);
        });
    }

    /**
     * 소유자 문서를 보관한다 (STO-05, STO-06).
     *
     * <p>파일을 {@code .archive/}로 먼저 옮기고 인덱스 행을 지운다. DB가 실패하면 파일을 원래 자리로 되돌린다.
     * 되돌리기도 실패하면 운영 장애로 ERROR log를 남긴다(T-21).
     *
     * @param ownerId 로그인한 소유자 GitHub ID
     * @param uuid    문서 UUID
     * @throws DocumentNotFoundException 없거나 다른 소유자의 문서 (404)
     * @throws StorageException          파일을 옮기지 못했을 때 (500)
     */
    public void archive(long ownerId, String uuid) {
        withLock(uuid, () -> {
            Document current = findOwned(ownerId, uuid);
            String from = current.getFilePath();
            String to = DocumentFileStore.archivePathOf(from);
            store.move(from, to);
            try {
                Instant now = now();
                tx.executeWithoutResult(status -> {
                    Document d = documents.findByUuidAndOwnerGithubId(uuid, ownerId)
                            .orElseThrow(DocumentNotFoundException::new);
                    documents.delete(d);
                    documents.flush();
                    audits.save(new AuditEvent(AuditEventType.DOCUMENT_ARCHIVED, ownerId, AuditTargetType.DOCUMENT, uuid, now));
                });
            } catch (RuntimeException dbFailure) {
                try {
                    store.move(to, from);
                    log.warn("document archive rolled back: index update failed uuid={}", uuid);
                } catch (RuntimeException restoreFailure) {
                    log.error("RECONCILE_REQUIRED OPERATION_FAILURE document archive rollback failed: file is in "
                            + ".archive but index still lists it uuid={} archivedPath={}", uuid, to);
                    throw new ReconcileRequiredException(dbFailure);
                }
                throw dbFailure;
            }
            log.info("document archived uuid={}", uuid);
            history.commit(DocumentHistory.Action.ARCHIVE, uuid);
            return null;
        });
    }

    /**
     * 소유자 문서의 공개 범위를 바꾼다 (STO-03, STO-04, DOC-03, T-12, T-20).
     *
     * <p>순서:
     * <ol>
     *   <li>원래 파일 내용을 읽어 둔다.</li>
     *   <li>파일을 새 경로로 원자적으로 옮긴다({@code private/{id}/} ↔ {@code public/}, 파일 이름은 그대로).</li>
     *   <li>새 경로에서 Front Matter의 {@code scope}·{@code updated_at}을 서버가 다시 만들어 원자적으로 쓴다.</li>
     *   <li>DB 인덱스(공개 범위, 경로) + 감사 이벤트 {@code DOCUMENT_PUBLISHED}/{@code DOCUMENT_UNPUBLISHED}.</li>
     * </ol>
     * 2~4 중 하나가 실패하면 원래 내용을 원래 경로로 되돌린다. 되돌리기도 실패하면 ERROR
     * {@code RECONCILE_REQUIRED} log를 남긴다. 성공으로 처리하지 않는다.
     *
     * @param ownerId 로그인한 소유자 GitHub ID
     * @param uuid    문서 UUID
     * @param target  바꿀 공개 범위
     * @param version 마지막으로 읽은 버전 (STO-07)
     * @return 바뀐 문서 (본문 포함, 새 버전). 이미 그 범위면 바꾸지 않고 지금 문서
     * @throws DocumentNotFoundException 없거나 다른 소유자의 문서 (404)
     * @throws VersionConflictException  버전이 다를 때 (409)
     * @throws StorageException          파일을 옮기지 못했을 때 (500)
     */
    public DocumentView changeScope(long ownerId, String uuid, DocumentScope target, Long version) {
        if (version == null) {
            throw new InvalidFileValueException("version is required");
        }
        return withLock(uuid, () -> {
            Document current = findOwned(ownerId, uuid);
            if (!current.getVersion().equals(version)) {
                throw new VersionConflictException(current.getVersion());
            }
            String from = current.getFilePath();
            String originalContent = store.read(from);
            FrontMatterCodec.Parsed original = codec.read(originalContent);
            if (current.getScope() == target) {
                return DocumentView.of(current, original.body());
            }
            String fileName = from.substring(from.lastIndexOf('/') + 1);
            String to = (target == DocumentScope.PUBLIC ? "public/" : "private/" + OwnerIds.toFileValue(ownerId) + "/")
                    + fileName;
            Instant now = now();
            FrontMatter old = original.frontMatter();
            FrontMatter fm = new FrontMatter(old.uuid(), old.title(), old.type(), target.fileValue(), old.ownerId(),
                    old.summary(), old.keywords(), old.createdAt(), now);
            AuditEventType event = target == DocumentScope.PUBLIC
                    ? AuditEventType.DOCUMENT_PUBLISHED : AuditEventType.DOCUMENT_UNPUBLISHED;
            boolean moved = false;
            try {
                store.move(from, to);
                moved = true;
                writeFile(to, fm, original.body());
                Document saved = tx.execute(status -> {
                    Document d = documents.findByUuidAndOwnerGithubId(uuid, ownerId)
                            .orElseThrow(DocumentNotFoundException::new);
                    d.changeScope(target, to, now);
                    Document flushed = documents.saveAndFlush(d);
                    audits.save(new AuditEvent(event, ownerId, AuditTargetType.DOCUMENT, uuid, now));
                    return flushed;
                });
                log.info("document scope changed uuid={} scope={}", uuid, target.fileValue());
                history.commit(target == DocumentScope.PUBLIC
                        ? DocumentHistory.Action.PUBLISH : DocumentHistory.Action.UNPUBLISH, uuid);
                return DocumentView.of(saved, original.body());
            } catch (RuntimeException failure) {
                if (moved && !restoreAfterScopeFailure(uuid, from, to, originalContent)) {
                    throw new ReconcileRequiredException(failure);
                }
                throw failure;
            }
        });
    }

    /** 원래 내용을 원래 자리로 되돌린다. 되돌리기도 실패하면 RECONCILE_REQUIRED log를 남기고 false. */
    private boolean restoreAfterScopeFailure(String uuid, String from, String to, String originalContent) {
        try {
            store.write(to, originalContent, written -> { });
            store.move(to, from);
            log.warn("document scope change rolled back uuid={}", uuid);
            return true;
        } catch (RuntimeException restoreFailure) {
            log.error("RECONCILE_REQUIRED document scope change failed and rollback failed uuid={} indexPath={} "
                    + "filePath={}", uuid, from, to);
            return false;
        }
    }

    /**
     * 소유자의 활성 문서 목록 (본문 없이). 보관한 문서는 나오지 않는다(STO-06).
     *
     * @param ownerId 로그인한 소유자 GitHub ID
     * @return 고친 시각이 늦은 순서. 최대 1,000개
     */
    public List<DocumentSummary> list(long ownerId) {
        return documents.findTop1000ByOwnerGithubIdOrderByUpdatedAtDescIdDesc(ownerId).stream()
                .map(DocumentSummary::of).toList();
    }

    /**
     * 소유자 문서를 Tag·검색어로 찾는다 (SRCH-01~03, TKIK001-D025). 둘 다 없으면 {@link #list}와 같다.
     *
     * @param ownerId 로그인한 소유자 GitHub ID
     * @param tag     Tag 하나 (전체 일치, 대소문자 무시). null·빈 값이면 조건 없음
     * @param q       검색어 (제목·요약·Tag, 모든 단어 포함). null·빈 값이면 조건 없음
     * @return 고친 시각이 늦은 순서, 최대 1,000개
     * @throws InvalidFileValueException Tag 모양이 틀렸거나 검색어가 규칙에 맞지 않을 때 (400)
     */
    public List<DocumentSummary> search(long ownerId, String tag, String q) {
        String t = cleanTag(tag);
        String query = SearchQuery.toBooleanQuery(q);
        if (t == null && query == null) {
            return list(ownerId);
        }
        return loadInOrder(search.findOwnedIds(ownerId, t, query)).stream().map(DocumentSummary::of).toList();
    }

    /**
     * 소유자 문서의 Tag별 문서 수 (Tag 모아보기). 보관한 문서는 인덱스에 없어 빠진다.
     *
     * @param ownerId 로그인한 소유자 GitHub ID
     * @return 많은 순
     */
    public List<TagCounts.TagCount> tags(long ownerId) {
        return TagCounts.count(search.ownedKeywords(ownerId));
    }

    /**
     * Tag 필터 값을 검사한다. 모양이 틀리면 400.
     *
     * @param tag 입력
     * @return 앞뒤 공백을 지운 Tag. 없으면 null
     */
    static String cleanTag(String tag) {
        if (tag == null || tag.isBlank()) {
            return null;
        }
        String t = tag.strip();
        if (!Keywords.isValidTag(t)) {
            throw new InvalidFileValueException("tag is not valid");
        }
        return t;
    }

    /**
     * id 목록 순서대로 문서를 읽는다.
     *
     * @param ids 문서 내부 id (범위 조건을 건 쿼리 결과)
     * @return 같은 순서의 문서
     */
    List<Document> loadInOrder(List<Long> ids) {
        java.util.Map<Long, Document> byId = new java.util.HashMap<>();
        for (Document d : documents.findAllById(ids)) {
            byId.put(d.getId(), d);
        }
        return ids.stream().map(byId::get).filter(java.util.Objects::nonNull).toList();
    }

    /**
     * 소유자 문서를 본문과 함께 읽는다.
     *
     * @param ownerId 로그인한 소유자 GitHub ID
     * @param uuid    문서 UUID
     * @return 문서
     * @throws DocumentNotFoundException 없거나 다른 소유자의 문서 (404)
     * @throws StorageException          파일을 읽지 못했을 때 (500)
     */
    public DocumentView read(long ownerId, String uuid) {
        Document d = findOwned(ownerId, uuid);
        return DocumentView.of(d, readBody(d));
    }

    /**
     * 인덱스 행에 해당하는 파일의 본문을 읽는다. 공개 문서 읽기도 이 메서드를 쓴다.
     *
     * @param d 문서 인덱스 행
     * @return 본문 (Front Matter 제외)
     * @throws StorageException 파일이 없거나, 읽지 못하거나, 형식이 깨졌거나, UUID가 다를 때
     */
    String readBody(Document d) {
        try {
            FrontMatterCodec.Parsed parsed = codec.read(store.read(d.getFilePath()));
            if (!parsed.frontMatter().uuid().equals(d.getUuid())) {
                throw new StorageException("document file uuid does not match index");
            }
            return parsed.body();
        } catch (InvalidFileValueException | StorageException e) {
            log.error("document file unreadable uuid={} reason={}", d.getUuid(), e.getMessage());
            throw e instanceof StorageException se ? se : new StorageException("document file is invalid", e);
        }
    }

    private Document findOwned(long ownerId, String uuid) {
        return documents.findByUuidAndOwnerGithubId(uuid, ownerId).orElseThrow(DocumentNotFoundException::new);
    }

    private void writeFile(String path, FrontMatter fm, String body) {
        String content = codec.write(fm, body);
        if (content.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > DocumentRules.MAX_FILE_BYTES) {
            throw new InvalidFileValueException("document exceeds " + DocumentRules.MAX_FILE_BYTES + " bytes");
        }
        store.write(path, content, written -> {
            FrontMatterCodec.Parsed back = codec.read(written);
            if (!back.frontMatter().equals(fm) || !back.body().equals(body)) {
                throw new StorageException("document file did not round-trip");
            }
        });
    }

    private Document indexAfterFileWrite(String uuid, java.util.function.Supplier<Document> work) {
        try {
            return tx.execute(status -> work.get());
        } catch (DocumentNotFoundException | VersionConflictException e) {
            throw e;
        } catch (RuntimeException e) {
            // 파일은 이미 바뀌었다. 상태는 따로 저장하지 않고 Re-index(D9)로 고친다(TKIK001-D026).
            log.error("INDEX_DIRTY document file written but index update failed uuid={} error={}",
                    uuid, e.getClass().getSimpleName());
            throw new IndexDirtyException(e);
        }
    }

    private <T> T withLock(String uuid, java.util.function.Supplier<T> work) {
        return locks.withDocument(uuid, work);
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.SECONDS);
    }

    /** 입력을 다듬고 검사한다 (DOC-04, DOC-05). DTO와 Front Matter 재파싱이 같은 규칙을 쓴다(T-17). */
    private static Clean clean(DocumentInput input) {
        if (input == null) {
            throw new InvalidFileValueException("request body is required");
        }
        String title = input.title() == null ? null : input.title().strip();
        DocumentRules.checkTitle(title);
        String summary = input.summary() == null ? null : input.summary().replace("\r\n", "\n").strip();
        if (summary != null && summary.isEmpty()) {
            summary = null;
        }
        DocumentRules.checkSummary(summary);
        // 모양만 여기서 본다. 표에 있는지·쓸 수 있는지는 DocumentTypeService.checkSelectable이 본다(D033).
        String type = input.type();
        DocumentRules.checkTypeCode(type);
        List<String> tags = Keywords.normalize(input.tags());
        String body = input.body() == null ? "" : input.body().replace("\r\n", "\n");
        return new Clean(title, type, summary, tags, body);
    }

    private record Clean(String title, String type, String summary, List<String> tags, String body) {
        Clean {
            Objects.requireNonNull(body);
        }
    }
}
