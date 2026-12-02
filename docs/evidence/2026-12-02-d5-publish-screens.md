# D5 공개·공개 해제, 문서 화면, 공개 페이지, Markdown 렌더링 확인

- 확인: 2026-12-02, AI Agent (claude_code), drafted_by: ai_agent
- 환경: dell-debian, Spring Boot 4.2.0, Next.js 16.4.6, react-markdown 10.1.0, Vitest 5.1.2, jsdom 31.0.1
- 관련: STO-03, STO-04, STO-06, AUTHZ-01~03, ARC-09, SEC-05, T-11, T-12, T-14, T-20, DONE-02, TKIK001-D016, D017, D021, D022, D023, 이슈 schware/aidev-TKIK001#9

## 1. Spring Boot 자동 테스트

```bash
src/backend/scripts/gradle.sh --with-docker test
```

- `BUILD SUCCESSFUL in 1m 51s`, 테스트 150개(기존 141 + 9), 실패 0

| 테스트 ID | 테스트 (`DocumentScopeTest`) | 결과 |
|---|---|---|
| T-12 | `t12_publishMovesFileRewritesScopeAndAudits`: 파일이 `public/`으로 옮겨지고 Front Matter `scope: public`, `created_at`·본문 그대로, DB 경로 갱신, `DOCUMENT_PUBLISHED` 1건, 응답 `publicPath=/p/query-notes-bcde0000`, 공개 API가 본문을 준다 | 통과 |
| T-12 | `t12_publishWithoutConfirmIsRejected`: `confirm` 없음·`false` → 400, 파일·공개 API 그대로 | 통과 |
| T-12 | `t12_unpublishMovesBackAndPublicApiStopsServing`: `private/`으로 돌아오고 `DOCUMENT_UNPUBLISHED`, 공개 API 404 | 통과 |
| T-12 | `t12_otherAccountCannotPublishAndStaleVersionGets409`: 다른 계정 404, 옛 버전 409, 버전 없음 400 | 통과 |
| T-11 | `t11_anonymousCannotChangeOrArchivePublicDocument`: 비로그인 공개 해제·보관·수정·공개 API POST → 401, 공개 문서 그대로 | 통과 |
| T-20 | `t20_dbFailureRestoresOriginalFileAndPath`: 이동 뒤 DB 실패 → 원래 경로·내용으로 복원 | 통과 |
| T-20 | `t20_fileRewriteFailureAlsoRestores`: 새 위치 쓰기 실패 → 복원, DB `PRIVATE` 그대로 | 통과 |
| T-20 | `t20_rollbackFailureIsReconcileRequired`: 복원도 실패 → ERROR `RECONCILE_REQUIRED ...`, log에 본문 없음 | 통과 |
| STO-06 | `listShowsOnlyOwnActiveDocuments`: 내 문서만, 본문 없음, 보관 후 빠짐, 비로그인 401 | 통과 |

## 2. Next.js 자동 테스트 (D023)

```bash
docker run --rm -u "$(id -u):$(id -g)" -e HOME=/tmp -v "$PWD/src/frontend:/work" -w /work node:24-slim sh -c 'npm test'
```

- `Tests 16 passed (16)`. `npx tsc --noEmit`, `npx eslint .` 오류 없음

| 테스트 ID | 테스트 | 결과 |
|---|---|---|
| T-14 | `Markdown.test.tsx`: `<script>` 없음, 생 HTML·`onerror`·`onclick`·`<iframe>`·`<img>` 없음, `javascript:`(대소문자 섞어도)·`data:`·`vbscript:`·`//다른-사이트` 링크·이미지 제거, 안전한 링크(`https`, `/p/...`, `mailto`)는 유지, 코드 블록 안 `<script>`는 글자로만 | 통과 |
| T-14 | 제목·Tag·요약의 `<img onerror>`·`<script>`가 글자 그대로 보이고 요소로 만들어지지 않음 | 통과 |
| D017 | ```` ```sql ```` 블록에 `language-sql`과 `.hljs-keyword` 클래스 | 통과 |
| D016 | `lib.test.ts`: 주소에서 8자리·전체 UUID id 꺼내기, 모양이 다르면 null, 301 판단 | 통과 |
| D017 | Tag 7개면 "1개를 지워" 안내, 대소문자 무시 중복, ```` ```sql ```` 블록만 모으기, `query` 틀 | 통과 |

T-14는 렌더링 컴포넌트 하나를 검사한다. 내 문서 화면·공개 문서·편집 미리보기가 모두 이 컴포넌트를 쓴다(D021 결론 3).

## 3. Docker 실제 환경 (Next.js 경유, 비로그인)

개발 DB에 합성 공개 문서 1건(제목에 `<script>alert(1)</script>`, 본문에 `<script>`와 `javascript:` 링크, ```` ```sql ```` 블록)을 직접 넣고 확인한 뒤 지웠다.

| 요청 | 결과 |
|---|---|
| `GET /api/public/documents/e2e0d5aa` | `path=/p/d5-check-script-alert-1-script-e2e0d5aa` |
| `GET /p/old-title-e2e0d5aa` | **301** → 정식 주소 |
| `GET /p/<전체 UUID>` | **301** → 정식 주소 |
| `GET /p/d5-check-script-alert-1-script-e2e0d5aa` | 200. HTML에 `<script>alert` 없음, 제목은 `&lt;script&gt;...`로 escape, `href="javascript` 없음, `hljs-keyword` 있음 |
| `GET /p/zzzz-00000000`, `GET /p/no-id`, 깨진 `%` 인코딩 | **404** |

frontend log: `[proxy] public page status=404`

### 실패와 조치

- 처음에는 없는 공개 문서 주소가 **200**이었다(화면은 "없음"). 페이지를 Suspense로 나눠 보내 상태 코드가 먼저 200으로 나가기 때문이다. `src/proxy.ts`가 페이지보다 먼저 404를 주도록 고쳤다.
- `next build`가 `useParams()`를 Suspense 밖에서 쓴다고 실패했다(`cacheComponents`). 상세·편집 화면 본체를 컴포넌트로 옮기고 page 파일에서 Suspense로 감쌌다.
- vitest 설치가 `@types/node` 20과 충돌했다. 실행 환경(Node 24)에 맞춰 `@types/node`를 24로 올렸다.

## 4. Sun&Moon 브라우저 확인 (대기)

GitHub 로그인이 필요해 AI Agent가 할 수 없다. 아래를 확인하고 결과를 이 절에 적는다.

- [ ] 로그인 → `/documents` → 새 문서(유형 "쿼리") → 틀이 들어감
- [ ] 본문 ```` ```sql ```` 블록에 쿼리 → "쿼리에서 테이블 이름 찾기" → 후보를 눌러 Tag에 넣기
- [ ] Tag 7개 → 안내 문장과 저장 버튼 막힘
- [ ] 미리보기에서 SQL 색상
- [ ] 저장 → 상세 → 공개(확인 창) → 공개 주소를 **로그인하지 않은 창**(시크릿 창)에서 열기
- [ ] 편집에서 제목 변경 → 옛 공개 주소가 새 주소로 301
- [ ] 공개 해제 → 시크릿 창에서 404
- [ ] 보관 → 목록에서 사라짐

## 5. Week 1 Exit Gate (DONE-02)

- 비로그인으로 열리는 문서 경로: `GET /api/public/documents/{id}`(PUBLIC만)와 `/p/...` 화면뿐이다. 나머지 문서·검색·관리 API는 401(T-01, T-09, T-11). 공개 API·공개 화면은 비공개·없음을 같은 404로 준다(T-07, 3절).
- 판정: 자동 테스트 기준 통과. 4절 브라우저 확인 뒤 최종 판정한다.
