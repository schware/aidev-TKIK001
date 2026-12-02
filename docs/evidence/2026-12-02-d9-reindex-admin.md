# D9 Re-index, 관리 상태 화면 확인

- 확인: 2026-12-02, AI Agent (claude_code), drafted_by: ai_agent
- 환경: dell-debian, Spring Boot 4.2.0, Testcontainers (MySQL 8.4), git, Next.js 16.4.6, Vitest 5.1.2
- 관련: IDX-01~06, STO-08, DATA-03, AUTH-05, OPS-07, T-23, T-24, T-25, T-26, TKIK001-D026, D029, 이슈 schware/aidev-TKIK001#17

## 1. 범위 (TKIK001-D029)

- Re-index는 소유자가 `/admin`에서 누를 때만 실행.
- 파일이 없는 색인 행은 지우고 보고서에 남김(IDX-06 변경).
- 계정 DB 백업 없음(OPS-06, T-27 해당 없음).

## 2. Spring Boot 자동 테스트

```bash
src/backend/scripts/gradle.sh --with-docker test
```

- `BUILD SUCCESSFUL in 1m 51s`, 테스트 200개(기존 189 + 11), 실패 0

| 테스트 ID | 테스트 (`ReindexTest`) | 결과 |
|---|---|---|
| T-25 | `t25_rebuildsIndexFromFilesWithScopeOwnerAndValueConversion`: 행 없는 파일 2개 → 2건 추가, `PUBLIC`/`PRIVATE`, `QUERY`, Tag `,dbo.Orders,sql-tuning,`, 소유자·경로 복구. 사용자 행 수·역할 그대로 | 통과 |
| T-25 | `t25_ownerMismatchOrTeamScopeFailsValidationAndUserIsUntouched`: 다른 소유자의 파일, `scope: team` 파일 → `FAILED`, 행 0, 사용자 그대로 | 통과 |
| D026 | `d026_indexDirtyIsFixedByReindex`: 색인은 옛 제목, 파일은 새 제목 → 수정 1건으로 맞춰짐. 두 번째 실행은 수정 0 | 통과 |
| T-23 | `t23_validationFailureKeepsPreviousIndex`: 깨진 Front Matter, 파일 이름과 다른 UUID(중복) → `FAILED`, 기존 행 제목 그대로. 보고서에 제목 없음 | 통과 |
| T-23 | `t23_pathScopeMismatchFails`: `public/`에 `scope: private` → 실패 | 통과 |
| T-23 | `t23_runsUnderMaintenanceLock`: `DocumentLocks.withMaintenance` 안에서 실행(쓰기가 기다리는 동작은 D7 `DocumentLocksTest`가 확인) | 통과 |
| T-24 | `t24_indexRowWithoutFileIsRemovedAndReported`: 파일 없는 행 → 삭제, 보고서 `removed`에 UUID·경로 | 통과 |
| IDX-02 | `idx02_archiveTmpGitAndSymlinksAreNotIndexed`: `.archive`·`.tmp-*`는 무시, symlink는 검사 실패 | 통과 |
| IDX-04 | `uuidOfAnotherOwnerFails`: 다른 소유자 행의 UUID → 실패, 그 행의 소유자 그대로 | 통과 |
| OPS-07 | `adminApiRunsReindexAndShowsStatus`: `POST /api/admin/reindex` → OK, `GET /api/admin/status`에 색인 수·마지막 보고서·Git·스키마 | 통과 |
| AUTHZ | `adminApiIsOwnerOnlyAndNeedsCsrf`: 비로그인 401, CSRF 없으면 403 | 통과 |
| T-26 | (기존) `BootstrapAdminInitializerTest.otherExistingRowPreventsBootstrapAndNothingIsPromoted`, `existingDisabledOwnerIsNotReactivated` — 사용자 행이 있으면 자동 승격 없음 | 통과 |
| DATA-03 | (기존) `DocumentApiTest`·`DocumentScopeTest`가 생성·수정·공개·공개 해제·보관 감사 이벤트를 확인. 감사 이벤트를 고치거나 지우는 API 없음(`AuditEventRepository`를 부르는 곳은 `DocumentService`의 `save`뿐, 2026-12-02 코드 확인) | 확인 |

## 3. Next.js

- `Tests 21 passed (21)`, `tsc`·`eslint` 오류 없음.
- Docker: `GET /admin` 200(화면), 비로그인 `GET /api/admin/status` 401.

## 4. 확인하지 못한 것

- 로그인한 브라우저에서 `/admin`의 Re-index 버튼·보고서 표시(D5 증거 4절과 함께 Sun&Moon 확인).
- Re-index 시간: 문서 수천 건 기준 측정은 하지 않았다(가정: 몇 초).
