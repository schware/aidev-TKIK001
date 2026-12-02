# D4 문서 생성·수정·보관, File-first 저장, Front Matter, query 유형 확인

- 확인: 2026-12-02, AI Agent (claude_code), drafted_by: ai_agent
- 환경: dell-debian, Spring Boot 4.2.0, Testcontainers 2.0.5 (MySQL 8.4), SnakeYAML Engine 3.2, JSqlParser 5.4
- 관련: STO-01, STO-05, STO-06, DOC-01~08, SEC-05, ARC-05, T-09, T-13, T-15, T-17, T-21, T-28, TKIK001-D017, D018, D019, D020, 이슈 schware/aidev-TKIK001#7

## 1. 자동 테스트

```bash
src/backend/scripts/gradle.sh --with-docker test
```

- `BUILD SUCCESSFUL in 1m 16s`, 테스트 141개(기존 77 + 새로·바뀐 64), 실패 0 (`build/test-results/test/*.xml` 집계)

| 테스트 ID | 테스트 | 결과 |
|---|---|---|
| T-13 | `DocumentFileStoreTest.t13_pathsOutsideTheAllowedShapeAreRejected` 12개: `../`, 절대 경로, `%2e%2e`, 숫자가 아닌 소유자, `.md/../`, `public/../private`, 모양이 다른 보관 경로, `.txt`, 역슬래시, 대문자 UUID, 빈 값 → 읽기·쓰기 모두 거부 | 통과 |
| T-13 | `t13_symlinkedDirectoryIsRejected`, `t13_symlinkedFileIsNotRead`, `t13_symlinkedSubdirectoryAtStartupIsRejected`: 경로 중간·파일·시작 시 하위 폴더의 symlink 거부, 루트 밖에 파일이 생기지 않음 | 통과 |
| STO-01 | `createsSubdirectoriesAndWritesAtomically`, `failedVerificationLeavesOldFileAndNoTempFile`: 원자적 쓰기, 재파싱 실패 시 기존 파일 유지·임시 파일 없음 | 통과 |
| T-15 | `FrontMatterCodecTest.t15_aliasIsRejected`, `t15_anchorAloneIsRejected`, `t15_billionLaughsIsRejected`, `t15_overOneMibIsRejected` | 통과 |
| D019 | `d019_yaml11BooleansStayStrings`: Tag `no`, `ON`, `yes`가 문자열로 남음. `javaObjectTagsAreNotConstructed`: `!!javax.script...` 거부 | 통과 |
| T-17 | `t17_roundTripKeepsEveryValue`, `t17_invalidValuesAreRejectedOnReadToo`(유형·시각·대문자 UUID·`a..b`·201자·제어문자): 재파싱에서도 같은 규칙 | 통과 |
| T-17 | `DocumentApiTest.t17_invalidInputIsRejectedAndNothingIsWritten` 11개 입력(빈 제목, 201자, 제어문자, 모르는 유형, 유형 없음, Tag 7개, `a..b`, `.hidden`, `a,b`, 요약 1,001자, 1 MiB 초과 본문) → 400, DB 행·파일 없음 | 통과 |
| D017 | `FileDbValueConversionTest.d017_*`: `ORDER_ITEM`·`SALES.CUSTOMER_MASTER`·`dbo.Orders` 저장, 대소문자 보존, 대소문자 무시 중복 제거, Tag 7개 거부, LIKE 이스케이프(`ORDER\_ITEM`), 유형 `query` | 통과 |
| D017 | `sevenTagsMessageSaysAtMostSix`: Tag 7개 → 400 `keywords allow at most 6 tags` | 통과 |
| ARC-05, DOC-03 | `createWritesFileFirstThenIndexAndIgnoresServerOwnedFields`: JSON에 `scope=public`·`uuid`·`ownerId`·`createdAt`을 넣어도 무시, 비공개·`private/1001/{날짜}-{uuid}.md`, Front Matter와 DB Tag 일치, 감사 이벤트 1건 | 통과 |
| STO-07 | `staleVersionGets409AndFileIsUnchanged`: 옛 버전 → 409와 `currentVersion`, 파일 그대로. 버전 없음 → 400 | 통과 |
| STO-01 | `updateChangesFileAndIndexButKeepsServerOwnedFields`: 제목·유형·본문만 바뀌고 `scope`·`created_at`·경로 유지 | 통과 |
| STO-05 | `archiveMovesFileAndRemovesIndex`: `.archive/` + 원래 경로로 이동, 인덱스 삭제, 감사 이벤트, 이후 상세 404 | 통과 |
| T-28 | `t28_archivedPublicDocumentDisappearsFromPublicApi`: 공개 문서를 보관하면 짧은 id·전체 UUID 모두 404 (검색·Tag·Re-index는 D6·D9) | 통과 |
| T-21 | `DocumentArchiveFailureTest.t21_dbFailureRestoresFile`: 파일 이동 뒤 DB 실패 → 파일 원위치, 감사 이벤트 없음 | 통과 |
| T-21 | `t21_restoreFailureIsLoggedAsOperationFailure`: 되돌리기도 실패 → ERROR `OPERATION_FAILURE ...`, log에 본문 없음 | 통과 |
| T-09 | `t09_otherAccountAndAnonymousCannotUpdateOrArchive`: 다른 계정 → 수정·보관·조회 404, 비로그인 → 401, 파일·DB 그대로 | 통과 |
| AUTH-04 | `disabledOwnerCannotCreate` → 401. `createWithoutCsrfIsRejected` → 403 | 통과 |
| DOC-06 | `requestBodyOverTwoMibGets413` | 통과 |
| D020 | `SqlTableExtractorTest` 10개: 조인·서브쿼리·쉼표 조인·스키마, `WITH` 별칭 제외, 주석 제외, Oracle 힌트·`CONNECT BY`, `V$SESSION` 제외, MS-SQL `[dbo].[T]`·`TOP`·`WITH (NOLOCK)`·`GO`, `#tmp` 제외, 대소문자 중복, 해석 실패 → `parsed=false` | 통과 |
| D020 | `DocumentApiTest.sqlTablesApiReturnsCandidates`: API 응답, DB에 아무것도 저장 안 함 | 통과 |
| AUTHZ-03 | `DocumentAccessTest`(D3) 12개: 실제 파일을 쓰도록 바꾸고 공개 API `body` 확인, 비로그인 차단 목록에 보관·쿼리 API 추가 | 통과 |

## 2. Docker 실제 환경 (dell-debian)

데이터 폴더를 Sun&Moon이 만들었다(2026-12-02): `/srv/data/aidev-tkik001/contents/{private,public,.archive}`, 소유자 10001:10001 (`ls -la`로 확인).

`docker compose build backend` → `docker compose up -d --wait backend`:

```text
DbMigrate : Migrating schema `archive` to version "2 - add query document type"
DbMigrate : Successfully applied 1 migration to schema `archive`, now at version v2
ContentsConfig : contents root ready dir=/data/contents
StartupLogger : archive-api started version=0.0.1-SNAPSHOT db=mysql/archive schemaVersion=2 port=8080
```

- 컨테이너 사용자 `uid=10001(app)`가 `/data/contents/private/`에 파일을 만들 수 있었고, 서버 쪽에도 10001 소유로 보였다(확인 후 지움).
- Next.js 경유 비로그인 `POST /api/documents`, `POST /api/tools/sql-tables` → 403 (CSRF 단계에서 먼저 거절).

## 3. 확인하지 못한 것

- 실제 GitHub 로그인 세션으로 브라우저에서 문서를 만드는 흐름은 화면(D5)이 생긴 뒤 확인한다. API 동작은 1의 MockMvc 테스트로 확인했다.
- 파일은 썼는데 DB가 실패한 경우(`INDEX_DIRTY`)는 ERROR log만 남긴다. 상태 표시·재처리는 D7.
- 문서 잠금은 JVM 안에서만 동작한다. backend가 하나라는 전제다(가정). D7(문서별 잠금)에서 다시 본다.
