# 독립 AI 검토 안내서 (D10)

- 작성: 2026-12-02, AI Agent (claude_code), drafted_by: ai_agent
- 근거: TKIK001-D030 결론 3, 00.common §12.3, 이슈 schware/aidev-TKIK001#19
- 대상: `main`의 현재 코드 전체 (D10 PR이 merge된 뒤의 `main`). PR #6(D3), #8(D4), #10(D5), #12(D6)의 `high` 위험 검토를 이것으로 대신한다.

## 이 문서를 받은 검토자(새 AI 세션)에게

- 이 코드를 쓴 세션과 **다른 세션**이어야 한다(§12.3). 이 문서는 볼 곳을 줄이려는 안내일 뿐, 결론을 정해 주지 않는다. 여기 적힌 설명이 틀렸을 수 있다고 보고 코드를 직접 확인한다.
- 먼저 읽는다: `CLAUDE.md`, `current-state.md`, `docs/design/backend.md`, `docs/design/frontend.md`. 결정 기록은 `records/07.decision/`(특히 아래 표의 ID).
- 코드는 고치지 않는다. 찾은 것만 보고한다.
- 결과는 항목마다 **Blocking / Warning / Suggestion / No Issue** 중 하나로 적고, 근거(파일:줄)와 재현 방법을 붙인다. 결과 파일: `docs/evidence/YYYY-MM-DD-independent-review.md` (사람이 저장).

## 제품과 전제 (요약)

- 개인 생각 아카이브. 사용자는 소유자 1명(GitHub OAuth, `BOOTSTRAP_ADMIN_GITHUB_ID`만 로그인). 소유자가 고른 문서만 로그인 없이 읽힌다(D005).
- 원본은 서버 폴더의 Markdown 파일, DB(MySQL)는 다시 만들 수 있는 색인(ARC-01). Git은 서버 안 변경 이력, 원격 없음(D027).
- 운영은 HTTP + IP 허용 목록(D003, D004). 데이터는 "공개되어도 되는 데이터"만(SEC-08).
- 개인 규모라 일부 명세 방어를 결정으로 줄였다(D026, D027, D029). **줄인 것 자체는 검토 대상이 아니다.** 단 로그인 없이 닿는 경로의 방어는 줄이지 않았다.

## 반드시 볼 것 (우선순위 순)

### 1. 로그인 없이 닿는 경로 (가장 중요)

| 경로 | 코드 | 결정 |
|---|---|---|
| `GET /api/public/documents/{id}`, `GET /api/public/documents?tag=&q=`, `GET /api/public/tags` | `document/PublicDocumentController`, `PublicDocumentService`, `PublicTagsController`, `DocumentSearchRepository` | D005, D016, D024, D025 |
| `/p`, `/p/{slug}-{id}` 화면, `src/proxy.ts`(301·404) | `src/frontend/src/app/p/**`, `src/frontend/src/proxy.ts`, `src/lib/backend.ts` | D016, D024 |
| `/api/auth/me`, 로그인 시작·callback, `/api/system/ping` | `auth/SecurityConfig`, `AuthController`, `OwnerOnlyOAuth2UserService` | D013 |

확인할 질문:
- 비공개 문서의 **존재**(제목·UUID·개수·Tag·Tag 개수)가 어떤 응답·상태 코드·응답 시간·정렬·301 대상으로든 새는가? (AUTHZ-03, T-07, T-10)
- `SecurityConfig`의 `permitAll`이 의도보다 넓은가? (메서드·하위 경로)
- 짧은 id(UUID 앞 8자리) 해석과 정식 id 계산(D016 결론 5)에서 비공개 문서가 영향을 주는가?
- 검색어(D025)·Tag 값이 SQL에 문자열로 이어 붙는 곳이 있는가? LIKE 이스케이프(`Keywords.likePattern`)는 맞는가?

### 2. 렌더링과 XSS (공개 페이지)

- `src/frontend/src/components/Markdown.tsx`(react-markdown, `skipHtml`, rehype-sanitize → rehype-highlight, `safeUrl`), `DocumentMeta.tsx`, `TagCloud.tsx`. D021, T-14.
- CSP: `src/frontend/next.config.ts`의 `headers()`. D030 (`'unsafe-inline'`를 알고 고른 정책).
- 질문: 정제를 우회하는 Markdown(링크·이미지·코드 블록 언어 이름·각주·표)이 있는가? `safeUrl`의 허용 목록에 빈틈이 있는가?

### 3. 파일·Git·입력 파싱 (서버 쓰기)

- `document/file/DocumentFileStore`(경로 모양, symlink, 원자적 쓰기), `FrontMatterCodec`(SnakeYAML Engine, Alias 거부), `history/GitRunner`·`DocumentHistory`(ProcessBuilder, 인자, 시간 제한), `document/ReindexService`. D018, D019, D028, D029. T-13, T-15, T-16.
- 질문: 허용 루트 밖에 쓰거나 읽을 길이 있는가? git 인자에 사용자 입력이 들어가는가? Re-index가 다른 소유자·사용자 행을 바꿀 수 있는가?

### 4. 세션·CSRF·권한

- `SecurityConfig`(CSRF `spa()`, 401·403), `AccountStatusFilter`(요청마다 ACTIVE 확인), 모든 `/api/documents/**`·`/api/admin/**`·`/api/tools/**`의 소유자 조건. D007, D014. T-03, T-05, T-09, T-11.
- 질문: GET으로 상태를 바꾸는 API가 있는가? 소유자 조건 없이 UUID만으로 찾는 곳이 있는가?

## 알려진 사항 (새로 보고하지 않아도 됨)

- `SecurityTest.anonymousMeSaysNotAuthenticatedAndIssuesCsrfCookie`가 D8에서 한 번 간헐적으로 실패(D8 증거 2절). D10에서 조사 중.
- 로그인 rate limit은 IP별이 아니라 전체 기준 1분 30번이다(`auth/LoginRateLimitFilter`, D030 "구현 조정"). Next.js가 클라이언트의 `X-Forwarded-For`를 그대로 넘겨 IP를 믿을 수 없기 때문이다. 리버스 프록시는 D11 전에 정한다.
- 실제 브라우저에서 CSP로 화면이 깨지지 않는지는 아직 사람이 확인하지 않았다.
- 외부 이미지 허용(D021 미해결 질문 1), Shiki·Playwright 등은 `docs/plan.md`의 MVP 이후 항목.

## 테스트 돌리는 법 (참고)

```bash
src/backend/scripts/gradle.sh --with-docker securityTest   # @Tag("security") 보안 회귀 모음
src/backend/scripts/gradle.sh --with-docker test           # 전체
docker run --rm -u "$(id -u):$(id -g)" -e HOME=/tmp -v "$PWD/src/frontend:/work" -w /work node:24-slim sh -c 'npm test'
```
