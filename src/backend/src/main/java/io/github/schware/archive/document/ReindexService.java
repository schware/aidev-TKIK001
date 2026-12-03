package io.github.schware.archive.document;

import io.github.schware.archive.common.value.InvalidFileValueException;
import io.github.schware.archive.document.file.DocumentFileStore;
import io.github.schware.archive.document.file.FrontMatter;
import io.github.schware.archive.document.file.FrontMatterCodec;
import io.github.schware.archive.document.file.StorageException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Markdown 원본으로 문서 인덱스를 다시 만든다 (IDX-01~06, TKIK001-D026, D029).
 *
 * <ol>
 *   <li>유지보수 잠금을 잡는다. 그동안 문서 쓰기는 기다린다(IDX-01, STO-08).</li>
 *   <li>{@code private/}, {@code public/}의 {@code .md}만 읽는다. symlink·{@code .tmp-*}·{@code .git}·{@code .archive}는
 *       보지 않는다(IDX-02).</li>
 *   <li>모든 파일을 먼저 검사한다: 경로 모양, Front Matter(D019), 파일 이름과 UUID 일치, UUID 중복,
 *       경로와 {@code scope}·소유자 일치, 소유자가 로그인한 소유자인지(IDX-03, IDX-04). 하나라도 실패하면 아무것도 바꾸지 않는다(IDX-05).</li>
 *   <li>모두 통과하면 한 트랜잭션으로 소유자의 인덱스를 파일에 맞춘다: 없는 행은 추가, 다른 행은 갱신,
 *       파일이 없는 행은 지운다(D029, IDX-06 변경). 사용자 행은 만들거나 바꾸지 않는다.
 *       유형 표에 없는 유형 코드(모양은 맞는 것)는 같은 트랜잭션에서 먼저 등록한다(TKIK001-D033 결론 6).
 *       검사 단계에서는 DB에 쓰지 않는다. 그래서 검사가 실패하면 유형도 등록되지 않는다(검토 R-9).</li>
 * </ol>
 * 보고서에는 경로·UUID·사유·개수만 넣는다. 제목·본문은 넣지 않는다(OPS-07). 마지막 보고서는 메모리에만 둔다(D029).
 */
@Service
public class ReindexService {

    private static final Logger log = LoggerFactory.getLogger(ReindexService.class);
    private static final Pattern FILE_UUID = Pattern.compile(
            "[0-9]{8}-([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})\\.md");

    private final DocumentRepository documents;
    private final DocumentFileStore store;
    private final FrontMatterCodec codec;
    private final DocumentLocks locks;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final DocumentTypeService types;
    private final AtomicReference<ReindexReport> last = new AtomicReference<>();

    /**
     * @param documents 문서 인덱스 저장소
     * @param store     문서 파일 저장소
     * @param codec     Front Matter 읽기
     * @param locks     유지보수 잠금
     * @param tx        DB 트랜잭션
     * @param clock     시계 (UTC)
     * @param types     문서 유형 공통코드 (모르는 유형 자동 등록, TKIK001-D033)
     */
    public ReindexService(DocumentRepository documents, DocumentFileStore store, FrontMatterCodec codec,
                          DocumentLocks locks, TransactionTemplate tx, Clock clock, DocumentTypeService types) {
        this.documents = documents;
        this.store = store;
        this.codec = codec;
        this.locks = locks;
        this.tx = tx;
        this.clock = clock;
        this.types = types;
    }

    /**
     * Re-index를 실행한다. 소유자가 관리 화면에서 누를 때만 부른다(D029).
     *
     * @param ownerId 로그인한 소유자 GitHub ID
     * @return 보고서. 검사 실패면 {@code status=FAILED}이고 인덱스는 그대로다
     */
    public ReindexReport run(long ownerId) {
        ReindexReport report = locks.withMaintenance(() -> doRun(ownerId));
        last.set(report);
        log.info("reindex finished status={} scanned={} added={} updated={} removed={} errors={} registeredTypes={}",
                report.status(), report.scanned(), report.added(), report.updated(), report.removed().size(),
                report.errors().size(), report.registeredTypes());
        return report;
    }

    /**
     * @return 마지막 Re-index 보고서. 재기동 후 아직 실행하지 않았으면 null
     */
    public ReindexReport lastReport() {
        return last.get();
    }

    private ReindexReport doRun(long ownerId) {
        Instant started = clock.instant();
        List<ReindexReport.Problem> errors = new ArrayList<>();
        Map<String, Parsed> byUuid = new HashMap<>();
        List<String> paths = scan(errors);
        for (String rel : paths) {
            Parsed p = check(rel, ownerId, errors);
            if (p != null && byUuid.putIfAbsent(p.fm.uuid(), p) != null) {
                errors.add(new ReindexReport.Problem(rel, p.fm.uuid(), "duplicate uuid (also " + byUuid.get(p.fm.uuid()).path + ")"));
            }
        }
        for (Parsed p : byUuid.values()) {
            if (documents.existsByUuidAndOwnerGithubIdNot(p.fm.uuid(), ownerId)) {
                // 같은 UUID가 다른 소유자의 행으로 있다. 소유자를 바꾸지 않는다(IDX-04).
                errors.add(new ReindexReport.Problem(p.path, p.fm.uuid(), "uuid belongs to another owner"));
            }
        }
        if (!errors.isEmpty()) {
            return ReindexReport.failed(started, clock.instant(), paths.size(), errors);
        }
        List<String> newTypes = types.missing(byUuid.values().stream().map(p -> p.fm.type()).toList());
        int[] counts = new int[2]; // added, updated
        List<ReindexReport.Removed> removed = new ArrayList<>();
        tx.executeWithoutResult(status -> {
            // 문서 행보다 먼저 넣어야 FK(documents.type → document_types.code)가 맞는다.
            types.registerFromReindex(newTypes);
            Set<String> seen = new HashSet<>();
            for (Document d : documents.findByOwnerGithubId(ownerId)) {
                Parsed p = byUuid.get(d.getUuid());
                if (p == null) {
                    removed.add(new ReindexReport.Removed(d.getUuid(), d.getFilePath()));
                    documents.delete(d);
                    continue;
                }
                seen.add(d.getUuid());
                if (d.restoreFrom(p.path, p.scope, p.fm.title(), p.type, p.fm.summary(),
                        Keywords.toDbValue(p.fm.keywords()), p.fm.createdAt(), p.fm.updatedAt())) {
                    counts[1]++;
                }
            }
            for (Parsed p : byUuid.values()) {
                if (seen.contains(p.fm.uuid())) {
                    continue;
                }
                Document d = new Document(p.fm.uuid(), p.path, ownerId, p.scope, p.fm.title(), p.type,
                        p.fm.summary(), Keywords.toDbValue(p.fm.keywords()), p.fm.createdAt());
                d.restoreFrom(p.path, p.scope, p.fm.title(), p.type, p.fm.summary(),
                        Keywords.toDbValue(p.fm.keywords()), p.fm.createdAt(), p.fm.updatedAt());
                documents.save(d);
                counts[0]++;
            }
            documents.flush();
        });
        for (ReindexReport.Removed r : removed) {
            log.warn("reindex removed index row without file uuid={} path={}", r.uuid(), r.path());
        }
        return ReindexReport.ok(started, clock.instant(), paths.size(), counts[0], counts[1], removed, newTypes);
    }

    /** private/, public/ 아래 .md 파일의 상대 경로 (IDX-02). */
    private List<String> scan(List<ReindexReport.Problem> errors) {
        List<String> out = new ArrayList<>();
        Path root = store.root();
        for (String top : new String[]{"private", "public"}) {
            Path dir = root.resolve(top);
            if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) {
                continue;
            }
            try (Stream<Path> walk = Files.walk(dir, 3)) {
                walk.forEach(p -> {
                    String rel = root.relativize(p).toString().replace('\\', '/');
                    String name = p.getFileName().toString();
                    if (Files.isSymbolicLink(p)) {
                        errors.add(new ReindexReport.Problem(rel, null, "symlink is not allowed"));
                    } else if (Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS) && name.endsWith(".md")
                            && !name.startsWith(".tmp-")) {
                        out.add(rel);
                    }
                });
            } catch (IOException e) {
                errors.add(new ReindexReport.Problem(top, null, "cannot list directory"));
            }
        }
        out.sort(String::compareTo);
        return out;
    }

    /** 파일 하나를 검사한다 (IDX-03, IDX-04). 실패하면 errors에 더하고 null. */
    private Parsed check(String rel, long ownerId, List<ReindexReport.Problem> errors) {
        if (!DocumentFileStore.isActivePath(rel)) {
            errors.add(new ReindexReport.Problem(rel, null, "path is not allowed"));
            return null;
        }
        Matcher m = FILE_UUID.matcher(rel.substring(rel.lastIndexOf('/') + 1));
        String fileUuid = m.matches() ? m.group(1) : null;
        FrontMatter fm;
        try {
            fm = codec.read(store.read(rel)).frontMatter();
        } catch (InvalidFileValueException | StorageException e) {
            errors.add(new ReindexReport.Problem(rel, fileUuid, e.getMessage()));
            return null;
        }
        if (!fm.uuid().equals(fileUuid)) {
            errors.add(new ReindexReport.Problem(rel, fm.uuid(), "file name and uuid differ"));
            return null;
        }
        if (!OwnerIds.toFileValue(ownerId).equals(fm.ownerId())) {
            errors.add(new ReindexReport.Problem(rel, fm.uuid(), "owner_id is not the owner"));
            return null;
        }
        DocumentScope scope = DocumentScope.fromFileValue(fm.scope());
        String expectedDir = scope == DocumentScope.PUBLIC ? "public/" : "private/" + fm.ownerId() + "/";
        if (!rel.startsWith(expectedDir)) {
            errors.add(new ReindexReport.Problem(rel, fm.uuid(), "path does not match scope or owner"));
            return null;
        }
        // 유형 코드 모양은 codec.read가 검사했다. 표에 있는지는 보지 않는다(없으면 등록, D033 결론 6).
        return new Parsed(rel, fm, scope, fm.type());
    }

    private record Parsed(String path, FrontMatter fm, DocumentScope scope, String type) {
    }
}
