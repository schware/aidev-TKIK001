package io.github.schware.archive.document;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.List;

/**
 * 문서 검색 인덱스의 한 행 (DATA-02, Tech §2.2).
 *
 * <p>문서의 원본은 Markdown 파일이고, 이 행은 파일에서 다시 만들 수 있는 인덱스다(ARC-01, DATA-05).
 * 본문은 저장하지 않는다. 값 표기는 DB 기준(대문자 enum, 쉼표로 감싼 Tag)이며, 파일 표기와의 변환은
 * {@link DocumentScope}, {@link OwnerIds}, {@link Keywords}가 한다(DOC-08). 유형은 파일과 같은 소문자 코드이고
 * {@code document_types.code}를 가리킨다(FK, TKIK001-D033).
 */
@Entity
@Table(name = "documents")
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "uuid", nullable = false, unique = true, length = 36, columnDefinition = "CHAR(36)")
    private String uuid;

    @Column(name = "file_path", nullable = false, unique = true, length = 512)
    private String filePath;

    @Column(name = "owner_github_id", nullable = false)
    private Long ownerGithubId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 16)
    private DocumentScope scope;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    /** 유형 코드 (파일 표기와 같다, TKIK001-D033) */
    @Column(name = "type", nullable = false, length = 30)
    private String type;

    @Column(name = "summary", columnDefinition = "TEXT")
    private String summary;

    @Column(name = "keywords", length = 1000)
    private String keywords;

    /** 낙관적 버전 검사(STO-07) */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** JPA 전용 */
    protected Document() {
    }

    /**
     * 새 문서 인덱스 행을 만든다. 저장은 호출한 쪽이 한다.
     *
     * @param uuid          문서 UUID
     * @param filePath      허용 루트 기준 상대 경로
     * @param ownerGithubId 소유자 GitHub 숫자 ID
     * @param scope         공개 범위
     * @param title         제목
     * @param type          유형 코드
     * @param summary       요약. 없으면 null
     * @param keywords      Tag (DB 표기 {@code ",a,b,"}). 없으면 null
     * @param createdAt     만든 시각 (UTC)
     */
    public Document(String uuid, String filePath, long ownerGithubId, DocumentScope scope, String title,
                    String type, String summary, String keywords, Instant createdAt) {
        this.uuid = uuid;
        this.filePath = filePath;
        this.ownerGithubId = ownerGithubId;
        this.scope = scope;
        this.title = title;
        this.type = type;
        this.summary = summary;
        this.keywords = keywords;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    /**
     * 공개 범위와 파일 경로를 바꾼다 (STO-03, STO-04). 파일 이동은 호출한 쪽이 먼저 한다.
     *
     * @param scope     새 공개 범위
     * @param filePath  새 상대 경로
     * @param updatedAt 바꾼 시각 (UTC)
     */
    public void changeScope(DocumentScope scope, String filePath, Instant updatedAt) {
        this.scope = scope;
        this.filePath = filePath;
        this.updatedAt = updatedAt;
    }

    /**
     * 파일에서 읽은 값으로 인덱스 행을 맞춘다 (Re-index, IDX-05). 소유자는 바꾸지 않는다(IDX-04).
     *
     * @param filePath  파일 상대 경로
     * @param scope     공개 범위
     * @param title     제목
     * @param type      유형 코드
     * @param summary   요약. 없으면 null
     * @param keywords  Tag (DB 표기). 없으면 null
     * @param createdAt 만든 시각 (UTC)
     * @param updatedAt 고친 시각 (UTC)
     * @return 바뀐 값이 있으면 true
     */
    public boolean restoreFrom(String filePath, DocumentScope scope, String title, String type, String summary,
                               String keywords, Instant createdAt, Instant updatedAt) {
        boolean changed = !java.util.Objects.equals(this.filePath, filePath) || this.scope != scope
                || !java.util.Objects.equals(this.title, title) || !java.util.Objects.equals(this.type, type)
                || !java.util.Objects.equals(this.summary, summary)
                || !java.util.Objects.equals(this.keywords, keywords)
                || !java.util.Objects.equals(this.createdAt, createdAt)
                || !java.util.Objects.equals(this.updatedAt, updatedAt);
        if (changed) {
            this.filePath = filePath;
            this.scope = scope;
            this.title = title;
            this.type = type;
            this.summary = summary;
            this.keywords = keywords;
            this.createdAt = createdAt;
            this.updatedAt = updatedAt;
        }
        return changed;
    }

    /**
     * 사용자가 바꿀 수 있는 값을 바꾼다. 서버 소유 값(UUID, 소유자, 공개 범위, 경로, 만든 시각)은 그대로다(DOC-03).
     *
     * @param title     제목
     * @param type      유형 코드
     * @param summary   요약. 없으면 null
     * @param keywords  Tag (DB 표기). 없으면 null
     * @param updatedAt 고친 시각 (UTC)
     */
    public void edit(String title, String type, String summary, String keywords, Instant updatedAt) {
        this.title = title;
        this.type = type;
        this.summary = summary;
        this.keywords = keywords;
        this.updatedAt = updatedAt;
    }

    public Long getId() {
        return id;
    }

    public String getUuid() {
        return uuid;
    }

    public String getFilePath() {
        return filePath;
    }

    public Long getOwnerGithubId() {
        return ownerGithubId;
    }

    public DocumentScope getScope() {
        return scope;
    }

    public String getTitle() {
        return title;
    }

    /**
     * @return 유형 코드 (파일 표기와 같다)
     */
    public String getType() {
        return type;
    }

    public String getSummary() {
        return summary;
    }

    /**
     * Tag 목록을 파일 표기로 돌려준다.
     *
     * @return Tag 목록. 없으면 빈 목록
     * @throws io.github.schware.archive.common.value.InvalidFileValueException DB 값이 깨졌을 때
     */
    public List<String> getKeywordList() {
        return Keywords.fromDbValue(keywords);
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
