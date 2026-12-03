# backend (archive-api)

- 작성: 2026-12-01, AI Agent (claude_code), drafted_by: ai_agent
- 위치: `src/backend/`
- 관련: TKIK001-D005, D007, D008, D012, D013, D014, D015, D016, D017, D018, D019, D020, D024, D025, D026, D027, D028, D029, D030, 이슈 schware/aidev-TKIK001#1, #3, #5, #7, #9, #11, #13, #15, #17, #19
- 갱신: 2026-12-02 D2 로그인·세션·CSRF (이슈 #3), 2026-12-02 D3 서버 인가·공개 문서 읽기 (이슈 #5), 2026-12-02 D4 문서 생성·수정·보관, File-first 저장, Front Matter, query 유형 (이슈 #7), 2026-12-02 D5 공개·공개 해제·목록 (이슈 #9), 2026-12-02 D6 Tag·검색, 비로그인 공개 목록 (이슈 #11), 2026-12-02 D7 저장 실패 구분·문서별 잠금 (이슈 #13), 2026-12-02 D8 Git 변경 이력 (이슈 #15), 2026-12-02 D9 Re-index·관리 상태 (이슈 #17), 2026-12-02 D10 로그인 rate limit·보안 테스트 모음 (이슈 #19), 2026-12-02 nginx 앞단·필터 경로 정규화 (TKIK001-D031, 이슈 #23), 2026-12-03 문서 유형 공통코드 (TKIK001-D033, 이슈 #35), 2026-12-03 log 파일·요청 번호 (TKIK001-D034, 이슈 #37)

## 하는 일

문서 Markdown 파일(원본)을 데이터 폴더에 쓰고, 문서 인덱스·사용자·감사 이벤트를 MySQL에 저장하며, `/api/*` API를 제공하는 Spring Boot 서버다. 브라우저는 Next.js를 거쳐 들어온다(ARC-08). 권한 판단은 여기서만 한다(AUTHZ-02). Markdown 렌더링은 하지 않는다(ARC-09).

지금(D4)은 로그인(소유자만)·세션·CSRF, 접근 행렬, 문서 생성·수정·보관·상세(본문 포함), 공개 문서 읽기(본문 포함), 쿼리 테이블 이름 후보 API가 있다. 공개·공개 해제·목록(D5), Tag 모아보기·Tag 검색·제목/요약 검색과 비로그인 공개 목록(D6)도 있다. 실패 상태(`INDEX_DIRTY`)·Git은 D7~D8에서 더한다.

## 입력과 출력

| API | 하는 일 | 인증 |
|---|---|---|
| `GET /api/system/ping` | 상태, 버전, DB 스키마 버전, 서버 시각(UTC) | 없음 (문서 정보 없음) |
| `GET /api/auth/me` | 로그인 여부, GitHub ID, 로그인명, 역할. `XSRF-TOKEN` 쿠키를 만든다 | 없음 |
| `GET /api/auth/oauth2/authorization/github` | GitHub 로그인 시작 (GitHub로 302) | 없음 |
| `GET /api/auth/login/oauth2/code/github` | GitHub callback. 성공 → `/`, 거부 → `/?login=denied` | 없음 |
| `POST /api/auth/logout` | 로그아웃. 204 | CSRF 헤더 필요 |
| `GET /api/public/documents/{id}` | 공개 문서 하나. `id`는 UUID 앞 8자리 또는 전체 UUID(소문자). 비공개·없음·형식 오류 모두 같은 404 `{"error":"not_found"}` (D016) | 없음 |
| `GET /api/documents?tag=&q=` | 소유자 활성 문서 목록(본문 없음, 고친 순, 최대 1,000). `tag`: Tag 전체 일치, `q`: 검색어(D025). 규칙 위반 400 | `ADMIN` |
| `GET /api/documents/tags` | 소유자 문서의 Tag별 문서 수 | `ADMIN` |
| `GET /api/public/documents?tag=&q=` | 공개 문서 목록·검색 (본문 없음, `id`·`path` 포함) (D024) | 없음 |
| `GET /api/public/tags` | 공개 문서의 Tag별 문서 수 (비공개 Tag는 세지 않음) | 없음 |
| `POST /api/documents/{uuid}/publish` | 공개. `{"version":n,"confirm":true}`, confirm 없으면 400 | `ADMIN` + CSRF |
| `POST /api/documents/{uuid}/unpublish` | 공개 해제. `{"version":n}` | `ADMIN` + CSRF |
| `POST /api/documents` | 문서 생성. 항상 비공개. 201과 문서 | `ADMIN` + CSRF |
| `GET /api/documents/{uuid}` | 소유자 문서 하나(공개·비공개, 본문 포함). 다른 소유자 문서·없음은 404 | `ADMIN` |
| `PUT /api/documents/{uuid}` | 문서 수정. `version`이 다르면 409 | `ADMIN` + CSRF |
| `POST /api/documents/{uuid}/archive` | 문서 보관. 204 | `ADMIN` + CSRF |
| `GET /api/admin/status` | 관리 상태: 버전, 스키마, 내 문서 색인 수, Git 상태, 마지막 Re-index 보고서 (볼 때 계산) | `ADMIN` |
| `POST /api/admin/reindex` | Re-index 실행, 보고서 반환 (D029) | `ADMIN` + CSRF |
| `GET /api/admin/history` | Git 상태: 미커밋 변경 수(`GIT_DIRTY`), 마지막 commit, 마지막 실패 (D026, D027) | `ADMIN` |
| `POST /api/admin/history/commit` | 남은 변경을 지금 commit (복구 절차, T-19) | `ADMIN` + CSRF |
| `GET /api/document-types` | 문서 유형 목록(사용 중지 포함, `sort_order`·`code` 순). `{code, displayName, bodyTemplate, sortOrder, useYn}` (D033) | `ADMIN` |
| `POST /api/document-types` | 유형 추가. 201. 같은 코드(사용 중지 포함) 409 `type_exists`, 규칙 위반 400 | `ADMIN` + CSRF |
| `PUT /api/document-types/{code}` | 표시 이름·본문 틀·순서·`useYn` 수정. 코드는 바꾸지 않는다. 없는 코드 404. **지우는 API는 없다**(D033 결론 2) | `ADMIN` + CSRF |
| `POST /api/tools/sql-tables` | `{"sql":"..."}` → `{"tables":[...],"parsed":true}`. 테이블 이름 후보만, 저장 없음 (D020) | `ADMIN` + CSRF |
| 그 밖의 `/api/**` | 로그인한 `ACTIVE` `ADMIN`만. 아니면 401 | 필요 |
| `GET /actuator/health` | 컨테이너 healthcheck용. Next.js가 넘기지 않는 경로라 외부로 나가지 않는다 | 없음 |

## 기술

- Java 25, Spring Boot 4.2.0, Gradle 9.9.3 Kotlin DSL + Wrapper (D008, D012)
- Spring Web MVC, Spring Data JPA(Hibernate), Flyway, Bean Validation, Actuator, MySQL Connector/J
- 패키지: `io.github.schware.archive`

## 구조

| 위치 | 내용 |
|---|---|
| `db/migration/V1__create_users_documents_audit_events.sql` | 테이블 3개 (Tech §2.1~2.3 DDL 그대로) |
| `user/` | `User` 엔티티, `Role`, `AccountStatus` (DATA-01) |
| `document/` | `Document` 엔티티(DATA-02), 값 변환 `DocumentScope`, `OwnerIds`, `Keywords` (DOC-08) |
| `document/DocumentType`, `DocumentTypeRepository`, `DocumentTypeService`, `DocumentTypeController` | 문서 유형 공통코드 표 `document_types`, 관리 API, 저장 때 유형 검사(`checkSelectable`), Re-index 자동 등록 (D033) |
| `audit/` | `AuditEvent` 엔티티, 이벤트 종류 (DATA-03). 추가만 하고 수정·삭제 없음 |
| `common/value/` | 파일 표기 enum 공통 변환 `FileValueEnum`, `InvalidFileValueException` |
| `common/web/RequestLoggingFilter` | 요청 log |
| `common/StartupLogger` | 시작·종료 log |
| `system/` | `SystemController`(ping), `AppInfo`(버전·스키마 버전) |
| `auth/SecurityConfig` | 접근 규칙, OAuth2 로그인 경로, CSRF, 로그아웃, 401 처리 |
| `auth/OwnerOnlyOAuth2UserService` | GitHub 사용자 정보에서 숫자 `id`를 꺼내 소유자만 통과 (AUTH-01, AUTH-02) |
| `auth/BootstrapAdminInitializer` | 시작할 때 사용자 테이블이 비어 있으면 소유자 ADMIN 생성 (AUTH-05) |
| `auth/LoginRateLimitFilter` | 로그인 시작·callback 전체 1분 N번(기본 30) 제한, 넘으면 429 + `Retry-After` (D030). IP별 아님 — IP별 제한은 앞단 nginx가 한다(D031). 경로는 `RequestPaths`로 비교 |
| `auth/AccountStatusFilter` | 로그인한 요청마다 DB에서 `ACTIVE` 확인. 아니면 세션을 끊고 401 (AUTH-04) |
| `auth/AuthController` | `/api/auth/me` |
| `auth/AuthProperties` | `app.auth.base-url`, `app.auth.bootstrap-admin-github-id`. 없으면 시작 실패 |
| `user/UserRepository` | 사용자 저장소 |
| `document/DocumentRepository` | 문서 저장소. 소유자·공개 범위 조건을 메서드 이름에 넣어 DB 조회 단계에서 건다. UUID만으로 찾는 메서드는 없다 |
| `document/PublicDocumentKeys` | 공개 주소 계산: ASCII slug, 짧은 id, `/p/...` 경로, 요청 id 형식 검사 (D016) |
| `document/PublicDocumentService` | 공개 문서 조회(`PUBLIC`만)와 정식 id 결정 |
| `document/PublicDocumentController` | `GET /api/public/documents/{id}` |
| `document/SearchQuery` | 검색어 → Boolean 검색식 (D025) |
| `document/DocumentSearchRepository` | Tag·검색 SQL. 범위 조건을 메서드마다 SQL에 고정, 사용자 값은 바인딩 |
| `document/TagCounts` | Tag별 개수 (대소문자 무시, 가장 오래된 문서의 표기) |
| `document/PublicListItem`, `PublicTagsController` | 공개 목록 응답, 공개 Tag API |
| `document/OwnerDocumentController` | `/api/documents` 생성·상세·수정·보관 |
| `history/GitRunner` | `git` 명령 실행: 셸 없음, 인자 배열, `-C` 저장소 고정, 환경 변수 비우고 설정 격리, 시간 제한 10초, 출력 64 KiB까지 (D028, OPS-03) |
| `history/DocumentHistory` | 시작 시 저장소 준비, 저장마다 commit(관리 경로만, 고정 메시지), 상태 계산 (D027) |
| `history/HistoryController` | `/api/admin/history` 상태·복구 |
| `document/ReindexService`, `ReindexReport` | Re-index: 검사 → 파일 기준 교체 → 보고서 (D029) |
| `document/AdminController` | `/api/admin/status`, `/api/admin/reindex` |
| `document/DocumentLocks` | 문서별 잠금(같은 UUID는 하나씩, 다른 문서는 동시에)과 유지보수 잠금(Re-index용, STO-08). 단일 인스턴스 전제 |
| `document/IndexDirtyException`, `ReconcileRequiredException` | 저장 실패 구분 (D026) |
| `document/DocumentService` | File-first 저장 순서, 문서 잠금, 보관과 되돌리기, 본문 읽기 |
| `document/DocumentInput`, `DocumentView` | 요청(폼 값, YAML 없음)과 응답 |
| `document/DocumentRules` | 제목·요약·크기 규칙 (DOC-04, DOC-06) |
| `document/DocumentApiErrors` | 400·404·409·500(`index_dirty`, `reconcile_required`, `storage_error`) 응답 모양 |
| `document/file/DocumentFileStore` | 허용 루트 안에서만 읽기·쓰기·이동. 경로 모양 검사, symlink 거부, 원자적 쓰기 |
| `document/file/FrontMatterCodec`, `FrontMatter` | Front Matter 만들기·읽기 (D019) |
| `document/file/ContentsConfig` | 데이터 폴더 확인 (없으면 기동 실패) |
| `query/SqlTableExtractor`, `SqlTablesController` | 쿼리 테이블 이름 후보 (D020) |
| `audit/AuditEventRepository` | 감사 이벤트 저장 (추가만) |
| `common/web/RequestSizeLimitFilter` | `/api` 요청 본문 2 MiB 제한, 넘으면 413. 경로는 `RequestPaths`로 비교 |
| `common/web/RequestPaths` | 필터가 비교할 경로: 원문 `getRequestURI()`가 아니라 컨테이너가 디코딩·정규화한 `servletPath + pathInfo`. `/api/%61uth/...` 같은 인코딩 경로로 필터를 피하지 못하게 한다(#21 W-1) |
| `common/ClockConfig` | UTC 시계 |
| `db/migration/V2__add_query_document_type.sql` | 유형 `QUERY` (D017) |
| `db/migration/V3__document_types.sql` | 유형 공통코드 표, 기본 4개, `documents.type` 소문자 + FK (D033) |

### 로그인 흐름 (D013, D014)

1. 화면의 "GitHub로 로그인" 링크 → `/api/auth/oauth2/authorization/github` (Next.js가 넘김) → Spring Boot가 `ARCHIVE_SESSION` 세션을 만들고 GitHub로 302. callback 주소는 `APP_BASE_URL` + `/api/auth/login/oauth2/code/github`로 고정이고, 요청에 넣은 주소는 쓰지 않는다(SEC-04).
2. GitHub 로그인 → callback → `OwnerOnlyOAuth2UserService`:
   - GitHub `id` ≠ `BOOTSTRAP_ADMIN_GITHUB_ID` → 거부(`not_owner`). 사용자 행을 만들지 않는다.
   - 소유자 행이 없음 → 거부(`owner_not_provisioned`). 로그인으로 행을 만들지 않는다.
   - 소유자가 `ACTIVE`가 아님 → 거부(`account_disabled`).
   - 통과 → 표시용 로그인명만 갱신. 권한은 DB의 역할(`ROLE_ADMIN`)에서만 나온다.
3. 성공 → `/`로 302(상대 주소). 거부 → `/?login=denied`. 이동할 주소를 요청에서 받지 않는다.
4. 이후 요청마다 `AccountStatusFilter`가 DB에서 상태를 다시 본다.
5. 세션은 메모리에 있다(D014). backend를 재기동하면 다시 로그인해야 한다.

### 세션과 CSRF (SEC-03)

| 쿠키 | 속성 | 용도 |
|---|---|---|
| `ARCHIVE_SESSION` | `HttpOnly`, `SameSite=Lax`, `Secure`는 `SESSION_COOKIE_SECURE`(지금 false, D004) | 로그인 세션 |
| `XSRF-TOKEN` | JavaScript가 읽을 수 있음 | 화면이 읽어 `X-XSRF-TOKEN` 헤더로 보낸다 |

- `SameSite=Lax`인 이유: GitHub에서 돌아오는 callback(다른 사이트에서 온 최상위 GET)에도 세션 쿠키가 실려야 OAuth `state` 확인이 된다. `Strict`면 로그인이 실패한다.
- GET이 아닌 요청은 `X-XSRF-TOKEN` 헤더가 쿠키 값과 같아야 한다(`csrf.spa()`). 없거나 틀리면 403.
- 403은 `/error`로 넘기지 않고 바로 응답한다. `/error`는 로그인 없이 열어 둔다(막으면 오류가 401로 바뀌어 보인다).
- `server.tomcat.use-relative-redirects=true`: 리디렉션 Location을 상대 경로로 보내 내부 주소(`backend:8080`)가 브라우저에 새지 않게 한다.

### 접근 행렬 (AUTHZ-01~03)

`SecurityConfig`의 규칙은 위에서부터 처음 맞는 것이 쓰인다.

1. `/api/system/ping`, `/actuator/health`, `/error`, `/api/auth/me`, 로그인 시작·callback → 모두 허용
2. `GET /api/public/documents/*`, `GET /api/public/documents`, `GET /api/public/tags` → 모두 허용(D024). GET이 아니거나 하위 경로(`/raw` 등)는 열지 않는다
3. 그 밖의 `/api/**` → `ROLE_ADMIN`. 로그인하지 않았으면 401
4. 로그인한 요청은 `AccountStatusFilter`가 DB에서 `ACTIVE`를 다시 본다(AUTH-04)
5. 컨트롤러는 소유자 조건(`owner_github_id`)이나 `scope = PUBLIC` 조건을 DB 조회에 건다. 2·3을 통과해도 조건에 맞지 않으면 404다

공개 목록·Tag·검색은 공개 문서만 대상으로 비로그인에 연다(D024).

### 공개 문서 주소 (TKIK001-D016)

- 화면 주소: `/p/{slug}-{id}`. 화면은 D5에서 만든다. API는 `id`만 받는다.
- `id`: UUID 앞 8자리. 앞 8자리가 같은 **공개** 문서끼리는 먼저 만든 문서(`created_at`, 같으면 `id` 순)가 8자리를 쓰고 나머지는 전체 UUID를 쓴다. 비공개 문서는 이 계산에 들어가지 않는다(존재가 드러나지 않게).
- `slug`: 제목을 소문자로 바꾸고 `a-z0-9`만 남긴다. 그 밖의 글자(한글 포함)는 하이픈 하나로 바꾸고, 앞뒤 하이픈을 없앤 뒤 60자에서 자른다. 남는 것이 없으면 `/p/{id}`.
- 응답의 `path`가 요청 주소와 다르면 화면(D5)이 301로 안내한다.
- 응답 필드: `id`, `slug`, `path`, `title`, `type`, `summary`, `tags`, `createdAt`, `updatedAt`. 소유자 ID, `scope`, 파일 경로는 넣지 않는다. 본문(`body`)은 D4에서 더한다.
- id 형식은 소문자만 받는다. 대문자·다른 형식은 없는 문서와 같은 404다.

### 문서 저장 (File-first, STO-01, D018)

파일이 원본이고 DB는 인덱스다(ARC-01). 순서:

1. 입력 검사·다듬기: 제목 1~200자, 요약 최대 1,000자(줄바꿈만 허용), 제어문자 거부, 유형(표에 있어야 하고, 사용 중지 유형은 지금 문서의 유형 그대로일 때만 — 400 `type is not registered`/`type is not in use`, D033), Tag 규칙(아래). 서버 소유 값(`uuid`, `scope`, `ownerId`, `createdAt`)은 JSON에 넣어도 무시한다(DOC-03).
2. 서버 값 정하기: 새 UUID, 공개 범위 `private`(ARC-05), 시각은 UTC 초 단위.
3. 문서 잠금(`DocumentLocks`: UUID별 잠금 + 유지보수 읽기 잠금, JVM 안) → 같은 폴더에 임시 파일 `.tmp-*.md` 쓰기·`fsync` → 다시 읽어 Front Matter·본문이 같은지 확인 → `ATOMIC_MOVE`. 원자적 이동이 안 되면 오류(덮어쓰기로 바꾸지 않음).
4. DB 인덱스 + 감사 이벤트(`DOCUMENT_CREATED`/`UPDATED`)를 한 트랜잭션으로.
5. Git commit (`DocumentHistory`, 아래 "변경 이력"). 실패해도 저장은 성공.

- 파일 위치: `private/{githubId}/{yyyyMMdd}-{uuid}.md`. 날짜는 만든 날(UTC)이고 수정해도 바뀌지 않는다(DOC-02).
- 3은 됐는데 4가 실패하면 ERROR `INDEX_DIRTY ...` log를 남기고 500 `{"error":"index_dirty"}`. 상태를 따로 저장하지 않고 Re-index(D9)로 고친다(D026). 원본(파일)은 새 내용, 인덱스는 옛 내용이다.
- 파일 1개(Front Matter 포함) 최대 1 MiB(DOC-06). 넘으면 400. 요청 본문은 2 MiB까지 받고 넘으면 413.
- 경로 방어(SEC-05, T-13): 상대 경로는 `(private/{숫자}|public)/{8자리}-{uuid}.md`와 `.archive/` + 그 모양만 받는다. 정규화 뒤 루트 밖이면, 경로 어느 부분이 symlink면 거부한다. 시작할 때 루트가 없으면 기동 실패, 하위 폴더가 symlink여도 실패.
- 파일은 UTF-8만 읽는다. CP949 등은 오류.

### 동시 수정과 저장 실패 (STO-02, STO-07, D026)

- 같은 문서를 동시에 고치면 `DocumentLocks`가 한 요청씩 들여보낸다. 먼저 들어간 요청이 버전을 올리므로 나머지는 409 `version_conflict`(T-22).
- 잠금은 JVM 안에만 있다. backend는 한 인스턴스만 실행한다(ARC-07, D014). 여러 개를 띄우면 잠금이 맞지 않는다.
- Re-index(D9)는 `DocumentLocks.withMaintenance()`로 문서 쓰기를 모두 멈추고 한다(STO-08).
- 저장 실패 상태는 따로 저장하지 않는다(D026). 구분은 응답 코드와 ERROR log로 한다.

| 상황 | 응답 | log | 고치는 법 |
|---|---|---|---|
| 파일 저장 후 DB 실패 | 500 `index_dirty` | ERROR `INDEX_DIRTY ... uuid=` | Re-index (D9) |
| 보관·범위 변경 실패 + 되돌리기 실패 | 500 `reconcile_required` | ERROR `RECONCILE_REQUIRED ...` (경로 포함) | 파일 위치 확인 또는 Re-index |
| Git 실패 (D8) | 저장은 성공 | (D8) | Git 미커밋 변경으로 판단 (D8) |

### 변경 이력 (Git, STO-01 6단계, TKIK001-D027, D028)

- 저장소: `contents/` (컨테이너 `/data/contents`). **원격·push 없음.** 백업이 아니라 "생각이 바뀐 과정"의 기록이다. 디스크 고장 대비는 하지 않는다(D027).
- 앱 시작: `.git`이 없으면 `git init`, `.git/info/exclude`에 `.tmp-*`, 이미 있는 문서를 담아 `init` commit. 있으면 그대로(log `git history ready`).
- 저장마다(생성·수정·공개·공개 해제·보관): `git add -A -- private public .archive` → `git commit -m "<create|update|publish|unpublish|archive> <UUID>"`. 메시지에 제목·본문이 없다(T-16). UUID 모양이 아니면 거부.
- commit은 `DocumentHistory` 안에서 한 번에 하나(동시에 다른 문서를 저장해도 git이 충돌하지 않게). 서버와 공유하는 잠금 파일은 없다(STO-09 단순화).
- commit 실패: ERROR `GIT_DIRTY git commit failed action=... uuid=... reason=...`, 저장 응답은 성공. 남은 변경은 다음 저장 때 함께 commit되거나 `POST /api/admin/history/commit`(메시지 `pending`)으로 지금 commit한다.
- 저장 중 `.git`이 없어졌으면 빈 `init`만 만들고 변경은 원래 동작 이름으로 commit한다(이력이 init에 섞이지 않게).
- git이 없거나 초기화가 실패해도 앱은 뜬다(ERROR `GIT_DIRTY git history unavailable`). 문서 저장은 되고 이력만 빠진다.
- 서버에서 이력 보기 (`contents/` 소유자가 10001이라 safe.directory가 필요):

  ```bash
  git -c safe.directory=/srv/data/aidev-tkik001/contents -C /srv/data/aidev-tkik001/contents log --oneline
  git -c safe.directory=/srv/data/aidev-tkik001/contents -C /srv/data/aidev-tkik001/contents log -p -- public/
  ```

### Re-index (IDX-01~06, D026, D029)

소유자가 관리 화면(`/admin`)의 버튼을 누를 때만 실행한다. 자동·정기 실행은 없다.

1. `DocumentLocks.withMaintenance()` — 그동안 문서 저장은 기다린다(IDX-01, STO-08).
2. `contents/private/`, `contents/public/` 아래 `.md`만 읽는다. `.tmp-*`는 건너뛰고, symlink가 있으면 검사 실패. `.git`, `.archive`는 보지 않는다(IDX-02).
3. 모든 파일을 먼저 검사한다(IDX-03, IDX-04): 경로 모양, Front Matter(D019, 유형은 코드 모양만), 파일 이름과 `uuid` 일치, UUID 중복, `owner_id` = 로그인한 소유자, 경로와 `scope`·소유자 일치(`public/` ↔ `public`, `private/{id}/` ↔ `private`), 다른 소유자의 행에 같은 UUID가 없음. 하나라도 실패하면 **아무것도 바꾸지 않고** `FAILED` 보고서(IDX-05).
4. 모두 통과하면 한 트랜잭션으로 소유자의 색인을 파일에 맞춘다: 없는 행 추가, 다른 값 갱신(제목·유형·요약·Tag·범위·경로·시각), **파일이 없는 행은 삭제**하고 보고서 `removed`에 남김(D029, IDX-06 변경). 사용자 행은 만들거나 바꾸지 않는다. 유형 표에 없는 유형 코드는 같은 트랜잭션에서 **먼저 등록**한다(표시 이름 = 코드, 빈 틀, 맨 뒤, 사용, WARN `document type registered by reindex code=...`, D033 결론 6). 검사 단계는 DB에 쓰지 않아 검사가 실패하면 등록도 없다.
5. 보고서: 상태, 시각, 읽은 파일 수, 추가·수정 수, 지운 항목(UUID·경로), 실패 항목(경로·UUID·사유), 새로 등록한 유형(`registeredTypes`). 제목·본문 없음. 마지막 보고서는 메모리에만(재기동하면 사라짐).

- `INDEX_DIRTY`(파일은 새 내용, 색인은 옛 내용)는 Re-index의 "수정"으로 고쳐진다.
- 지운 항목의 파일을 되살리려면 Git 이력에서 경로를 찾는다: `git -c safe.directory=... -C /srv/data/aidev-tkik001/contents log --all -- <경로>` 후 `git show <commit>^:<경로>`(소유자 10001 권한 필요).
- 감사 이벤트는 Re-index로 쌓지 않는다(DATA-03의 문서 동작이 아니다).

### 보관 (STO-05, STO-06)

1. 파일을 `.archive/` + 원래 경로로 옮긴다(예: `.archive/private/1001/20261204-<uuid>.md`).
2. 인덱스 행 삭제 + 감사 이벤트 `DOCUMENT_ARCHIVED`.
3. 2가 실패하면 파일을 원래 자리로 되돌리고 WARN `document archive rolled back`. 되돌리기도 실패하면 ERROR `RECONCILE_REQUIRED OPERATION_FAILURE document archive rollback failed ... archivedPath=...`, 응답 500 `reconcile_required` — 사람이 파일을 원래 자리로 옮기거나 Re-index로 고친다.

보관한 문서는 인덱스에 없으므로 상세·공개 API에서 404다. 복원은 CLI Runbook(OPEN-08, D9 이후).

### 공개·공개 해제 (STO-03, STO-04, T-12, T-20)

1. 원래 파일 내용을 읽어 둔다.
2. 파일을 `private/{id}/` ↔ `public/`으로 원자적으로 옮긴다(파일 이름 그대로).
3. 새 위치에서 Front Matter `scope`·`updated_at`을 서버가 다시 만들어 원자적으로 쓴다.
4. DB(공개 범위, 경로) + 감사 이벤트 `DOCUMENT_PUBLISHED`/`DOCUMENT_UNPUBLISHED`.
5. 2~4가 실패하면 원래 내용을 원래 자리로 되돌리고 WARN `document scope change rolled back`. 되돌리기도 실패하면 ERROR `RECONCILE_REQUIRED document scope change failed and rollback failed uuid=... indexPath=... filePath=...`, 응답 500 `reconcile_required` — 사람이 파일 위치를 DB `file_path`에 맞추거나 Re-index로 고친다. 관리 상태 화면은 D9.

- 공개는 `confirm: true`가 있어야 한다(화면의 확인 동작, ARC-05). 이미 그 범위면 바꾸지 않고 지금 문서를 돌려준다.
- 상세 응답의 `publicPath`: 공개 문서의 정식 `/p/...` 주소(D016).

### Tag·검색 (SRCH-01~03, D017, D024, D025)

- 범위: 소유자 쿼리는 `owner_github_id = :owner`, 비로그인 쿼리는 `scope = 'PUBLIC'`를 SQL에 고정(`DocumentSearchRepository`). 결과 뒤에서 거르지 않는다.
- Tag 검색: `keywords LIKE :tagPattern ESCAPE '\\'`, 패턴은 `Keywords.likePattern()`(`_`·`%` 이스케이프). DB 정렬 규칙이 `_ci`라 대소문자 무시. Tag 모양이 틀리면 400.
- 검색: `MATCH(title, summary, keywords) AGAINST(:query IN BOOLEAN MODE)`. `:query`는 `SearchQuery`가 만든다: 단어 앞뒤 `+ - < > ( ) ~ * " @` 제거, 2글자 미만 단어 제외, 단어마다 `+"단어"`, 100자·5단어 상한. 남는 단어가 없거나 상한을 넘으면 400.
- MySQL `ngram_token_size=2`(개발 DB·Testcontainers 기본값). 1글자는 찾지 못한다. 본문은 DB에 없으므로 검색되지 않는다(SRCH-03).
- Tag 모아보기: 범위 조건을 건 `keywords` 값만 읽어 Java에서 센다. 같은 Tag는 대소문자 무시, 표기는 가장 먼저 만든 문서 것.
- 공개 목록의 `id`·`path`: 공개 문서 전체를 만든 순서로 한 번 읽어 앞 8자리별 첫 문서를 정한다(D016 결론 5).
- 검색어와 Tag 값은 log에 남기지 않는다. 400이면 INFO `document request rejected reason=...`(규칙 이름만).

### Front Matter (D019)

```yaml
---
uuid: "3f2a9c1b-..."
title: "Order tuning"
type: "query"
scope: "private"
owner_id: "1001"
summary: "고친 이유"
keywords:
  - "ORDER_ITEM"
  - "dbo.Orders"
created_at: "2026-12-04T01:02:03Z"
updated_at: "2026-12-04T01:02:03Z"
---
본문 Markdown
```

- 서버만 만든다. 값은 모두 큰따옴표 문자열(이스케이프 포함). `summary`는 없으면 줄을 쓰지 않는다. `keywords`가 없으면 `[]`.
- 읽을 때: SnakeYAML Engine Failsafe 스키마(모든 값이 문자열, Java 객체 생성 없음). Alias·Anchor, 모르는 필드, 중복 키, 빠진 필수 필드, 규칙에 맞지 않는 값은 거부. CRLF 파일도 읽는다. 다시 읽은 값이 쓴 값과 같아야 저장이 끝난다.

### Tag 규칙 (D017)

- 최대 6개, 개당 50자. 한글·영문 대소문자·숫자·`-`·`_`·`.`. 대소문자 보존.
- `.`로 시작·끝, `..` 포함은 거부. 같은 Tag인지는 대소문자 무시(먼저 나온 표기를 남김).
- 다듬기: 앞뒤 공백 제거, 안쪽 공백 → `-`, 이어진 `-` → 하나, 빈 항목 버림. 7개 이상이면 400 `keywords allow at most 6 tags`(화면이 지우도록 안내, D5).
- LIKE로 찾을 때는 `Keywords.likePattern()` + `ESCAPE '\\'`(D6).

### 쿼리 테이블 이름 후보 (D020)

- JSqlParser로 해석. 서브쿼리·`WITH`·쉼표 조인의 테이블을 뽑고 `WITH` 별칭·주석은 뺀다. 대괄호·따옴표·백틱은 벗긴다. MS-SQL `GO` 줄은 문장 구분으로 바꾼다.
- Tag 규칙에 맞지 않는 이름(Oracle `V$SESSION`, MS-SQL `#tmp`)은 후보에서 뺀다. 결과는 대소문자 무시 이름순.
- 해석 실패·3초 초과 → `{"tables":[],"parsed":false}`, WARN `sql table extraction failed reason=<예외 종류>`(쿼리 원문은 남기지 않음).
- 확인한 문법(테스트): Oracle 힌트·`CONNECT BY`·`START WITH`·`SYSDATE`, MS-SQL `[dbo].[T]`·`TOP`·`WITH (NOLOCK)`·`GO`·`SELECT INTO #tmp`.

### 파일↔DB 값 변환 (DOC-08)

| 항목 | 파일 | DB | 클래스 |
|---|---|---|---|
| 공개 범위 | `private`, `public` | `PRIVATE`, `PUBLIC` | `DocumentScope` |
| 유형 | 코드 (예: `thought`, `query`) | 같은 소문자 코드, `document_types.code` FK | `DocumentRules.checkTypeCode` (D033) |
| 소유자 | `owner_id` 문자열 | `owner_github_id` BIGINT | `OwnerIds` |
| Tag | `keywords` 목록 | `",a,b,"` | `Keywords` |

- 파일 값은 정확히 같은 표기만 받는다. 대문자, 앞뒤 공백, 옛 `team`은 `InvalidFileValueException`.
- 유형은 변환이 없다(D033). 파일을 읽을 때는 코드 모양(영문 소문자로 시작, 영문 소문자·숫자·`-`, 30자)만 본다. 표에 있는지·사용 중인지는 저장(`DocumentTypeService.checkSelectable`)과 Re-index가 본다. 코드 칸은 `utf8mb4_bin`(대소문자 구분)이고 DB CHECK(`REGEXP_LIKE`)도 모양을 막는다.
- `Keywords.toDbValue`/`fromDbValue`는 규칙에 맞는 Tag만 받는다. 입력 다듬기는 `Keywords.normalize`(위 Tag 규칙).
- DB 쪽 enum은 `@Enumerated(EnumType.STRING)`으로 이름(대문자)을 그대로 저장한다.

## 실행 방법

서버에 Java가 없다. 빌드·테스트는 컨테이너 안에서 한다(Sun&Moon, 2026-12-01).

```bash
src/backend/scripts/gradle.sh --with-docker test   # 전체 테스트. DB 테스트는 Testcontainers MySQL (D015). git 테스트는 이미지의 git
src/backend/scripts/gradle.sh --with-docker securityTest  # 보안 회귀 모음만 (@Tag("security"), D10)
src/backend/scripts/gradle.sh test                 # Docker 소켓 없이. DB 테스트는 실패한다
src/backend/scripts/gradle.sh bootJar     # jar 빌드

docker compose build backend              # 이미지 빌드 (Dockerfile 안에서 Gradle 빌드)
docker compose up -d --wait               # MySQL → backend 순서로 시작, healthy까지 대기
docker compose logs -f backend            # log 보기
docker compose stop backend               # 멈춤
```

- 테스트 결과: `src/backend/build/reports/tests/test/index.html`
- `--with-docker`는 Gradle 컨테이너에 Docker 소켓을 넘긴다. 그 컨테이너는 서버 root와 같은 권한을 얻을 수 있으므로 테스트할 때만 쓴다(D015).
- 테스트용 MySQL은 `src/test/.../TestcontainersConfiguration`이 띄운다. 테스트 JVM 하나에 컨테이너 하나, 데이터는 tmpfs(디스크에서는 시작이 2분을 넘겨 실패한 적이 있다). 처음 실행 기준 전체 약 3분.
- 테스트 설정(가짜 값)은 `src/test/resources/application-test.properties`.
- Gradle 캐시: `src/backend/.gradle-home/` (Git 제외). 지워도 다시 받는다.

## 설정

`application.yml`이 환경 변수를 읽는다. 값은 `.env` → `docker-compose.yml` → 컨테이너 환경 변수로 들어온다.

| 환경 변수 | 설명 |
|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | DB 위치. Compose 안에서는 `mysql:3306/archive` |
| `DB_APP_USER`, `DB_APP_PASSWORD` | 앱 계정 (DML만) — 비밀값, `.env` |
| `DB_MIGRATION_USER`, `DB_MIGRATION_PASSWORD` | Flyway 계정 (스키마 변경) — 비밀값, `.env` |
| `SERVER_PORT` | 기본 8080 |
| `APP_BASE_URL` | 브라우저가 보는 Next.js 주소. 개발 `http://localhost:3000`. callback URL을 만든다(AUTH-08) |
| `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET` | 개발용 GitHub OAuth App — 비밀값, `.env` |
| `BOOTSTRAP_ADMIN_GITHUB_ID` | 소유자 GitHub 숫자 ID. 로그인 허용 기준이자 bootstrap ID |
| `ARCHIVE_CONTENTS_DIR` | 문서 원본 루트. 컨테이너 안 `/data/contents`(compose가 정함). 서버 쪽은 `.env`의 `ARCHIVE_DATA_DIR` + `/contents` (D018). 없으면 기동 실패 |
| `SESSION_COOKIE_SECURE` | 기본 false (D004) |
| `SESSION_TIMEOUT` | 기본 30m (D014). compose가 `.env` 값을 넘긴다(#38 전에는 넘기지 않아 바꿀 수 없었다) |

- `ddl-auto: validate`: 스키마는 Flyway만 바꾸고, Hibernate는 엔티티와 테이블이 맞는지만 본다. 다르면 기동이 실패한다.
- DB 세션과 Hibernate 시간대는 UTC(DOC-07).
- Flyway는 DB 연결을 12번(5초 간격) 재시도하고, 끝내 실패하면 기동을 멈춘다(OPS-02).
- `server.forward-headers-strategy: none`: 전달 헤더를 신뢰하지 않는다(SEC-04). Next.js는 받은 `X-Forwarded-*`를 그대로 넘긴다. 앞단 nginx가 `X-Forwarded-For`·`X-Forwarded-Proto`·`X-Real-IP`를 접속 정보로 다시 쓰고 위험한 전달 헤더 8개를 비우지만(D031 정정 절), 그 밖의 헤더는 그대로 넘어온다. 앱은 전달 헤더를 믿지 않는다. `ForwardedHeadersTest`(T-35)가 확인한다.
- `app.auth.login-rate-limit-per-minute`(기본 30): 로그인 경로 전체 한도(D030).
- 컨테이너는 uid 10001(`app`)로 실행한다(D009 위험 완화).

## Log

- 표준 출력 + 파일 `${ARCHIVE_DATA_DIR}/logs/backend/app.log`(컨테이너 `/logs`). 날짜(UTC)가 바뀌면 `app-YYYY-MM-DD.log`로 나누고, 보관 10일·전체 1 GB를 넘으면 logback이 지운다(`.env`의 `LOG_RETENTION_DAYS`, `LOG_MAX_SIZE_MB`, TKIK001-D034). 테스트(test profile)는 파일에 쓰지 않는다. **파일을 열 수 없으면 기동하지 않는다**(Spring Boot가 log 설정 오류로 멈춤. log가 조용히 빠지지 않게 그대로 둔다, Sun&Moon 2026-12-03). 설정: `logback-spring.xml`, `application.yml`의 `logging.*`·`app.log.*`. 전체 구성은 `docs/design/dev-environment.md` "Log".
- 수준: 앱 코드(`io.github.schware.archive`)는 `.env`의 `BACKEND_LOG_LEVEL`(기본 `INFO`), 나머지는 `INFO`.
- 요청 번호: `RequestLoggingFilter`가 nginx의 `X-Request-Id`(16진수 32자)를 MDC `requestId`에 넣어 줄마다 `[rid=…]`로 붙인다. 없거나 모양이 다르면 새로 만든다(Next.js 서버가 직접 부른 요청 등). nginx 접근 log의 `rid=`와 같다(D034 결론 8).
- 감사 기록은 log가 아니라 DB `audit_events`와 문서 Git 이력이다(오래 보관, TKIK001-D035).
- 보기: `docker compose logs backend`(최근), 파일은 `logs/backend/`(소유자 계정 그룹이 읽음)
- 기본 Level `INFO`.

| 무엇을 보면 되나 | log |
|---|---|
| 시작 | `archive-api started version=... db=mysql/archive schemaVersion=1 port=8080` |
| 종료 | `archive-api stopping` |
| migration | `DbMigrate` 줄: `Successfully applied N migration` 또는 `No migration necessary` |
| 요청 | `method=GET path=/api/system/ping status=200 durationMs=12` (5xx는 ERROR). Spring Security보다 먼저 돌아서 로그인·로그아웃·401·403도 남는다 |
| bootstrap | `bootstrap admin created (users table was empty)` / ACTIVE ADMIN이 없으면 WARN `no ACTIVE ADMIN user exists` |
| Re-index | `reindex finished status=OK scanned=.. added=.. updated=.. removed=.. errors=..`, 지운 행 WARN `reindex removed index row without file uuid=... path=...` |
| Git 이력 | 시작 `git history initialized repository=...`(처음 한 번) / `git history ready`, 실패 ERROR `GIT_DIRTY git commit failed ...`, `GIT_DIRTY git history unavailable ...` |
| 로그인 | 성공 `login accepted githubId=... role=ADMIN`, 거부 WARN `login rejected reason=not_owner` 등 |
| 로그인 제한 | WARN `login rate limit exceeded limitPerMinute=...` (1분 창마다 한 번) |
| 세션 차단 | WARN `session rejected: account missing or not ACTIVE path=...` |
| 데이터 폴더 | 시작 시 `contents root ready dir=/data/contents` |
| 문서 저장 | `document created uuid=... type=...`, `document updated uuid=... version=...`, `document archived uuid=...` |
| 입력 거부 | INFO `document request rejected reason=...` (어떤 규칙인지. 제목·본문은 남기지 않음) |
| 버전 충돌 | INFO `document version conflict currentVersion=...` |
| **파일은 썼는데 DB 실패** | ERROR `INDEX_DIRTY document file written but index update failed uuid=...` |
| 공개 범위 변경 | `document scope changed uuid=... scope=public` |
| **범위 변경 되돌리기 실패** | ERROR `RECONCILE_REQUIRED document scope change failed and rollback failed ...` |
| **보관 되돌리기 실패** | ERROR `OPERATION_FAILURE document archive rollback failed ... archivedPath=...` |
| 파일 읽기 실패 | ERROR `document file unreadable uuid=... reason=...`, `document storage error reason=...` |
| 요청 너무 큼 | WARN `request body too large path=... contentLength=...` |
| 쿼리 해석 실패 | WARN `sql table extraction failed reason=...` |
| 공개 문서 없음 | INFO `public document not found` (비공개인지 없는지는 나누지 않는다. 요청 id는 요청 log의 path에 있다) |
| 소유자 문서 없음 | INFO `owner document not found` |

- 쿼리 문자열, 헤더, 쿠키, 요청 본문, DB 계정·비밀번호, OAuth 토큰·code·state, 세션 ID는 남기지 않는다. 거부된 다른 GitHub 계정의 정보도 남기지 않는다.

## 자주 고칠 곳

| 이런 요구 | 볼 곳 |
|---|---|
| 테이블·컬럼 변경 | `db/migration/`에 새 `V{n}__*.sql` 추가 (기존 파일은 고치지 않는다) + 해당 엔티티 |
| 파일↔DB 값 추가 (공개 범위 등) | enum(`DocumentScope` 등) + migration의 CHECK 제약 + `FileDbValueConversionTest` |
| Tag 규칙 변경 | `Keywords` |
| 요청 log 형식 | `RequestLoggingFilter` |
| DB 연결 재시도 | `application.yml`의 `spring.flyway.connect-retries` |
| 로그인 없이 열 API 추가 (예: 공개 목록, OPEN-10) | `SecurityConfig`의 `permitAll` 목록 + `DocumentAccessTest`의 T-01 차단 목록 |
| 공개 주소 규칙(slug 길이 등) | `PublicDocumentKeys` + `PublicDocumentKeysTest` |
| 검색어 규칙(상한, 최소 글자) | `SearchQuery` + `SearchQueryTest` (D025를 바꾸는 결정이 먼저 필요) |
| 공개 목록 응답 필드 | `PublicListItem` (T-10, `DocumentSearchTest`) |
| 공개 응답 필드 | `PublicDocument` (비공개 정보가 들어가지 않는지 T-07로 확인) |
| 문서 입력 규칙(제목·요약 길이) | `DocumentRules` + `FrontMatterCodecTest`, `DocumentApiTest` |
| Tag 규칙 | `Keywords` + `FileDbValueConversionTest` (D017을 바꾸는 결정이 먼저 필요) |
| Front Matter 필드 추가 | `FrontMatter`, `FrontMatterCodec`(REQUIRED/OPTIONAL, write 순서) + Master §6.2 |
| 문서 유형 추가·이름·본문 틀·사용 중지 | 코드 변경 없음. 관리 화면(`/admin`)의 "문서 유형" (D033) |
| 유형 코드 규칙 | `DocumentRules.checkTypeCode` + V3의 `chk_document_types_code` + 화면 `DocumentTypesAdmin`의 `pattern` (셋을 같이) |
| 유형 하나에만 붙는 동작 (예: `query`의 테이블 이름 후보) | 코드에서 유형 코드로 확인한다(`DocumentType.QUERY`, 화면 `QUERY_TYPE`, D033 결론 4) |
| 저장 경로 규칙 | `DocumentFileStore.ACTIVE_PATH` + `DocumentFileStoreTest` (T-13) |
| 테이블 이름 후보 규칙·시간 제한 | `SqlTableExtractor` + `SqlTableExtractorTest` |
| 요청 크기 상한 | `RequestSizeLimitFilter.MAX_BODY_BYTES` |
| 로그인 허용 규칙 | `OwnerOnlyOAuth2UserService` |
| 로그인 요청 한도 | `app.auth.login-rate-limit-per-minute`, `LoginRateLimitFilter` |
| 보안 테스트 추가 | 테스트 클래스에 `@Tag("security")`를 붙이면 `securityTest`에 들어간다 |
| 세션 시간 | `.env`의 `SESSION_TIMEOUT` |

## 의존하는 것

- MySQL 8.4 (`docker-compose.yml`의 `mysql`, `docs/design/dev-environment.md`)
- 데이터 폴더 `/srv/data/aidev-tkik001/contents` (bind mount, 소유자 uid 10001, D018)
- 라이브러리: SnakeYAML Engine 3.2 (Apache 2.0, D019), JSqlParser 5.4 (Apache 2.0/LGPL 2.1 중 Apache 2.0, D020)
- GitHub OAuth (`github.com/login/oauth/*`, `api.github.com/user`). 개발용 OAuth App은 callback `http://localhost:3000/api/auth/login/oauth2/code/github`
- 이미지: `eclipse-temurin:25-jdk`(빌드), `eclipse-temurin:25-jre` + `git`(실행, 이미지 약 716 MB — git으로 120 MB 늘어남, 2026-12-02 측정). 테스트·빌드용 `tkik001/gradle-jdk:25-git`(`scripts/gradle-jdk.Dockerfile`, `gradle.sh`가 처음 한 번 만든다)
- Maven Central (빌드 시 의존성 다운로드)
