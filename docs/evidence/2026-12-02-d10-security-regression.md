# D10 보안 회귀 테스트 정리, 남은 보안 항목, Week 2 Exit Gate

- 확인: 2026-12-02, AI Agent (claude_code), drafted_by: ai_agent
- 환경: dell-debian, Spring Boot 4.2.0, Testcontainers (MySQL 8.4), git, Next.js 16.4.6
- 관련: SEC-02~05, DOC-04~06, ARC-08, SRCH-01, IDX-04, DONE-02, T-05, T-07, T-08, T-13~T-17, T-35, TKIK001-D030, 이슈 schware/aidev-TKIK001#19

## 1. 실행 결과

```bash
src/backend/scripts/gradle.sh --with-docker securityTest   # @Tag("security") 13개 클래스
src/backend/scripts/gradle.sh --with-docker test
docker run --rm -u "$(id -u):$(id -g)" -e HOME=/tmp -v "$PWD/src/frontend:/work" -w /work node:24-slim sh -c 'npm test'
```

| 실행 | 결과 |
|---|---|
| `securityTest` (rate limit 추가 전) | `BUILD SUCCESSFUL in 22m 48s`, 116개, 실패 0. 서버 메모리 부족(swap 4.4 GB, I/O 압력 70%)으로 느렸다(4절) |
| `test` 전체 (rate limit 추가 후) | `BUILD SUCCESSFUL in 4m 37s`, 206개, 실패 0 |
| Next.js `npm test` | 21개 통과, `tsc`·`eslint` 오류 없음 |

## 2. T-번호별 확인 위치

| 테스트 ID | 확인하는 테스트 | 상태 |
|---|---|---|
| T-05 CSRF, OAuth callback, 리디렉션 | `SecurityTest.t05_*` (4개) | 통과 |
| T-07 공개 API는 PUBLIC만, 비공개 404 | `DocumentAccessTest.t07_*`, `DocumentSearchTest.t10_*`, Next.js proxy 404(D5·D6 증거) | 통과 |
| T-08 로그인 rate limit | `LoginRateLimitFilterTest` (4개): 로그인 두 경로가 한도를 함께 씀, 조작한 `X-Forwarded-For`로 못 피함, 다음 1분에 다시 허용·`Retry-After`, 다른 경로는 제한 없음 | 통과 (D030 구현 조정: 전체 기준) |
| T-13 경로 공격·symlink | `DocumentFileStoreTest.t13_*` (15개), `ReindexTest.idx02_*` | 통과 |
| T-14 렌더링 정제·escape | Next.js `Markdown.test.tsx`, `TagCloud.test.tsx` | 통과 |
| T-15 YAML Alias·1 MiB | `FrontMatterCodecTest.t15_*` (4개) | 통과 |
| T-16 Git 실행 방어 | `GitRunnerTest.t16_*`, `DocumentHistoryTest.t16_*`, `commitUsesFixedMessageAndOnlyManagedPaths` | 통과 |
| T-17 입력 검증 | `FrontMatterCodecTest.t17_*`, `DocumentApiTest.t17_*`, `FileDbValueConversionTest` | 통과 |
| T-35 전달 헤더 무시 | `ForwardedHeadersTest` (2개) + Docker 실제 확인(3절) | 통과 |
| 권한·IDOR (DONE-02) | `DocumentAccessTest.t01_*`(비로그인 차단 목록), `t09_*`, `DocumentScopeTest.t11_*`, `DocumentApiTest.t09_*`, `DocumentSearchTest`(다른 소유자), `ReindexTest.adminApiIsOwnerOnlyAndNeedsCsrf`, `DocumentGitTest.historyApiIsOwnerOnly` | 통과 |

## 3. Docker 실제 환경 (Next.js 경유)

- CSP 등 헤더: `/`, `/p`, `/documents`, `/admin`, `/p/x-00000000`(404) 모두 `Content-Security-Policy`가 붙음. `/api/*`(JSON)에는 붙지 않음(화면용이라 의도대로).
- T-35: `X-Forwarded-Host: evil.example`, `X-Forwarded-Proto: https`, `Forwarded: host=evil.example;proto=https`, `X-Forwarded-Port: 9999`를 붙여 `/api/auth/oauth2/authorization/github` → GitHub로 가는 `redirect_uri`가 `http://localhost:3000/api/auth/login/oauth2/code/github` 그대로, Location에 `evil` 없음.
- Next.js 16.4.6은 클라이언트의 `X-Forwarded-For`가 있으면 그대로 넘긴다(`server/base-server.js` 604행 `??=`). 그래서 rate limit을 전체 기준으로 했다(D030 구현 조정).

## 4. 간헐 실패 테스트 조사

- 대상: `SecurityTest.anonymousMeSaysNotAuthenticatedAndIssuesCsrfCookie` (`No cookie with name 'XSRF-TOKEN'`), D8에서 1번 실패.
- 그 뒤 실행: D8 단독 2회, D8 전체 1회, D9 전체 1회, D10 `securityTest` 1회, D10 전체 1회 — 모두 통과(6회 연속).
- **원인은 찾지 못했다.** 재현하지 못했다. 다시 실패하면 그때의 전체 log(`build/reports/tests`)를 남기고 조사한다. 짐작으로 코드를 고치지 않았다.

### 서버 메모리 (환경 문제)

- D10 중 `securityTest`가 22분 걸렸다. 그때 메모리 5.7 GB 중 남은 것 0.2 GB, swap 4.4 GB 사용, I/O 압력(`/proc/pressure/io`) some 약 75%.
- 가장 큰 사용처: VS Code Java 확장(redhat.java) JVM 4개 약 1.4 GB, 개발용 MySQL 약 0.5 GB, dockerd 약 0.4 GB, 테스트 JVM·테스트 MySQL 각 약 0.7 GB (`ps`, `docker stats`, 2026-12-02).
- 코드 문제가 아니다. Sun&Moon에게 알렸다. 프로세스는 끄지 않았다.

## 5. Week 2 Exit Gate

| 조건 | 근거 | 판정 |
|---|---|---|
| 모든 읽기·검색 경로에 owner/scope 필터 (SRCH-01) | `DocumentSearchRepository`가 범위 조건을 SQL에 고정. `DocumentRepository`에서 UUID로 찾는 메서드는 모두 소유자나 공개 범위 조건을 함께 받는다(예외: Re-index 검사용 `existsByUuidAndOwnerGithubIdNot`는 참·거짓만 돌려주고 응답에 쓰지 않음). `findAllById`는 범위 조건을 건 쿼리가 돌려준 id로만 부른다(`DocumentService.loadInOrder`). `DocumentSearchTest`(다른 소유자·비공개 제외), `DocumentAccessTest`, `DocumentScopeTest` | 통과 (자동 테스트 기준) |
| Re-index가 소유자·범위를 복원하고 소유자 계정을 바꾸지 않음 (IDX-04) | `ReindexTest.t25_*`, `uuidOfAnotherOwnerFails` | 통과 |

**판정: 자동 테스트 기준 통과.** 다만 다음이 남아 최종 판정은 아니다.
- 독립 AI 검토(TKIK001-D030 결론 3, 안내서 `docs/reviews/2026-12-02-d10-independent-review-brief.md`) — Sun&Moon이 새 세션에서 진행.
- 브라우저 확인(D5 증거 4절, CSP로 화면이 깨지지 않는지 포함) — 로그인 필요.
