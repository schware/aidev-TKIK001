# D7 저장 실패 구분, 문서별 잠금, 버전 충돌 확인

- 확인: 2026-12-02, AI Agent (claude_code), drafted_by: ai_agent
- 환경: dell-debian, Spring Boot 4.2.0, Testcontainers (MySQL 8.4), Next.js 16.4.6, Vitest 5.1.2
- 관련: STO-02, STO-07, STO-08, OPS-07, T-18, T-22, TKIK001-D026, 이슈 schware/aidev-TKIK001#13

## 1. 범위 (TKIK001-D026)

- 저장 실패 상태(`INDEX_DIRTY`, `RECONCILE_REQUIRED`)는 따로 저장하지 않는다. 응답을 `index_dirty`·`reconcile_required`로 구분하고 ERROR log를 남긴다. Re-index(D9)로 고친다.
- D7의 중심은 동시 수정 막기(STO-07)다.
- `GIT_DIRTY`·T-19는 D8.

## 2. Spring Boot 자동 테스트

```bash
src/backend/scripts/gradle.sh --with-docker test
```

- `BUILD SUCCESSFUL in 2m 26s`, 테스트 174개(기존 166 + 8), 실패 0

| 테스트 ID | 테스트 | 결과 |
|---|---|---|
| T-22 | `DocumentConcurrencyTest.t22_concurrentUpdatesOfSameVersionOnlyOneWins`: 같은 버전(0)으로 6개 스레드가 동시에 수정 → 1개만 성공, 5개는 `VersionConflictException`. 파일과 DB 모두 이긴 쪽 내용, 버전 1 | 통과 |
| T-22 | `t22_staleVersionOverApiGets409`: API로 같은 버전을 두 번 보내면 두 번째 409 `version_conflict` | 통과 |
| T-18 | `t18_fileSavedButDbFailedIsIndexDirty`: DB 트랜잭션 실패(스파이) → 500 `index_dirty`, 파일은 새 내용, DB는 옛 제목, ERROR log `INDEX_DIRTY ... uuid=`, log에 제목·본문 없음 | 통과 |
| T-18 | `t18_createWithDbFailureIsIndexDirtyToo`: 생성도 같은 구분 | 통과 |
| STO-02 | `invalidInputIsNotIndexDirty`: 입력 오류는 400이고 파일을 바꾸지 않음 | 통과 |
| STO-07 | `DocumentLocksTest.sameDocumentRunsOneAtATime`: 같은 UUID 8개 동시 → 안에 동시에 있는 수 최대 1, 끝나면 잠금 항목 0 | 통과 |
| STO-07 | `differentDocumentsDoNotWaitForEachOther`: 다른 UUID는 동시에 들어감 | 통과 |
| STO-08 | `maintenanceWaitsForDocumentWritesAndBlocksNewOnes`: 문서 쓰기 중에는 유지보수가 기다리고, 끝난 뒤 실행 | 통과 |
| D026 | `DocumentArchiveFailureTest.t21_restoreFailure...`, `DocumentScopeTest.t20_rollbackFailure...`: 되돌리기 실패 → `ReconcileRequiredException`(500 `reconcile_required`), ERROR `RECONCILE_REQUIRED` | 통과 |

### 실패와 조치

- `DocumentLocksTest.maintenanceWaits...`가 처음 실패했다. 테스트의 도우미 함수가 기다릴 래치를 먼저 내려 버려 쓰기 작업이 즉시 끝났기 때문이다(테스트 코드 문제). 래치를 그대로 기다리도록 고쳐 통과했다.

## 3. Next.js 자동 테스트

- `Tests 21 passed (21)`. `apiErrorMessage()`가 `index_dirty`·`reconcile_required`를 구분해 한국어로 안내한다. `tsc`, `eslint` 오류 없음.

## 4. 확인하지 못한 것

- 실제 MySQL을 멈춰 `INDEX_DIRTY`를 만드는 확인은 하지 않았다. 테스트에서는 트랜잭션을 스파이로 실패시켰다.
- 브라우저에서 탭 두 개로 같은 문서를 고쳐 409 안내를 보는 확인은 Sun&Moon 로그인 필요(D5 증거 4절과 함께).
