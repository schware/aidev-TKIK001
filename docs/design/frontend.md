# frontend (Next.js 화면 서버)

- 작성: 2026-12-01, AI Agent (claude_code), drafted_by: ai_agent
- 위치: `src/frontend/`
- 관련: TKIK001-D001, D007, D013, D016, D017, D021, D022, D023, D024, D025, D026, D029, D030, D031, D033, D034, D035, 이슈 schware/aidev-TKIK001#1, #3, #9, #11, #13, #17, #19, #25, #30, #31, #35
- 갱신: 2026-12-02 로그인·로그아웃 화면 (이슈 #3), 2026-12-02 문서 화면·공개 페이지·Markdown 렌더링 (이슈 #9), 2026-12-02 검색·Tag 모아보기·공개 목록 (이슈 #11), 2026-12-03 화면 전체 다듬기: Cobalt Archive 시안, 공통 머리글·부품, 세 칸 작업 화면 (이슈 #25), 2026-12-03 문서 유형 공통코드: 관리 화면 유형 관리, 폼·거르기·공개 화면이 API 값 사용 (TKIK001-D033, 이슈 #35), 2026-12-03 log 파일·요청 번호 (TKIK001-D034, 이슈 #37), 2026-12-03 로그인이 끝난 뒤 화면 처리: 401 공통 안내, 다시 로그인 뒤 돌아가기, 쓰던 내용 보관 (이슈 #38)

## 하는 일

브라우저가 보는 유일한 주소다(ARC-08). 화면을 그리고, `/api/*` 요청은 Spring Boot(backend)로 넘긴다. 권한 판단은 하지 않고 API가 준 결과만 보여 준다. Markdown을 HTML로 그리고 정제하는 일은 여기서만 한다(ARC-09, D021).

화면 모양은 Sun&Moon의 Cobalt Archive 시안(`docs/design/stitch_tkik001/`, 초기 명세 기준)을 따른다(#25, #30). 첫 시안 `stitch_ui/`는 같은 디자인 시스템의 이전 판이라 지웠다(#30). 시안은 Tailwind CDN·Google 글꼴·Material 아이콘을 외부에서 불러오지만, 여기서는 CSS Modules와 직접 그린 SVG로 옮겼다(D022, CSP D030). 시안 중 지금 API·결정에 없는 것(감사 이벤트 표, INDEX_DIRTY 개수, 파일 경로, 저장 응답의 Git 결과)은 넣지 않았다.

## 입력과 출력

| 경로 | 하는 일 |
|---|---|
| (모든 화면) | 머리글 막대: 로고·이름(홈), 메뉴(내 문서·관리 상태는 소유자만, 공개 아카이브), "로그인"(`/login`으로) 또는 로그인명·"새 문서 작성"·첫 글자 동그라미(로그아웃) |
| `/login` | 소유자 로그인 화면: "GitHub로 소유자 로그인"(OAuth 경로로 페이지 이동, D013), `?login=denied`이면 거부 안내, 안내 세 줄(D013·D014·D003·D004), 공개 아카이브로 돌아가기. 이미 로그인했으면 내 문서 링크 (#30) |
| `/` | 홈. `?login=denied`(서버가 거부 뒤 보내는 주소)이면 `/login?login=denied`로 넘긴다(#30). 비로그인: 소개 문장, 최근 공개 문서 5건, 공개 Tag. 소유자: 내 최근 문서 10건, 새 문서 버튼, Git 미커밋이 있으면 경고 띠 (#25) |
| `/documents` | 세 칸 작업 화면: 왼쪽 거르기(공개 범위·유형·Tag) / 가운데 검색과 목록 / 오른쪽 고른 문서 미리보기와 동작. 1100px보다 좁으면 미리보기 칸 없이 문서 화면으로 간다 |
| `/documents/new`, `/documents/{uuid}/edit` | 위 막대(돌아가기, 공개 범위, 본문 크기/1 MiB, md 파일 불러오기, 저장하기, 문서 공개하기), Front Matter 띠, 원문|미리보기 좌우(좁으면 탭) |
| `/documents/{uuid}` | 문서 화면: 미리보기 칸과 같은 `DocumentPanel` |
| `/admin` | 관리 상태: 카드 4개(서비스, 문서 색인, Git, 마지막 Re-index), Re-index 버튼(확인 창)과 보고서(새로 등록한 유형 포함) (D029), 문서 유형 관리(목록·추가·고치기·사용 중지·다시 사용, 지우기 없음) (D033) |
| `/p`, `/p?tag=`, `/p?q=` | 공개 아카이브: 왼쪽 공개 Tag("전체 (n)" 칩 포함, #30), 가운데 검색과 목록 (로그인 없음, D024). 검색창은 일반 GET 폼 |
| `/p/{slug}-{id}` | 공개 문서: 왼쪽 공개 Tag·공개 문서 목록, 가운데 760px 읽기 화면. 정식 주소가 아니면 301, 없거나 비공개면 404 (D016) |
| `/api/*` | `next.config.ts`의 rewrites로 `http://backend:8080/api/*`에 넘긴다 |
| 그 밖 (`/actuator/*` 등) | 넘기지 않는다. Next.js에 없는 경로라 404 |

## 기술

- Next.js 16.4.6 (2026-12-01 기준 npm `latest`), React 19.3.0, TypeScript, App Router, `src/` 디렉터리 (D007)
- Node.js 24 (`node:24-slim` 이미지, D007)
- `output: "standalone"`으로 이미지에 필요한 파일만 담는다.
- 스타일: UI 라이브러리·CSS 프레임워크 없음. 공통 CSS 변수(`src/app/globals.css`) + CSS Modules(`*.module.css`) (D022)
- Markdown: `react-markdown` 10.1.0, `remark-gfm` 4.0.1, `rehype-sanitize` 6.0.0, `rehype-highlight` 7.0.2 (D021)
- 테스트: Vitest 5.1.2 + Testing Library + jsdom (D023). `@types/node`는 실행 환경에 맞춰 24 (vitest가 22 이상을 요구)
- `next.config.ts`의 `cacheComponents: true` 때문에 주소 값(`useParams`)이나 요청마다 다른 데이터를 읽는 화면은 `<Suspense>` 안에 둔다
- `AGENTS.md`는 create-next-app이 만든 파일이다. `next dev`가 다시 만들므로 그대로 둔다.

## 구조

| 위치 | 내용 |
|---|---|
| `next.config.ts` | `/api/*` rewrites, standalone, `X-Powered-By` 끔, 모든 화면에 CSP·`nosniff`·`Referrer-Policy` (`CONTENT_SECURITY_POLICY`, D030). 보안 헤더는 nginx가 아니라 여기서만 낸다(D031 결론 6). `src/proxy.ts`가 만든 404에도 붙는다(2026-12-02 curl 확인) |
| `src/app/layout.tsx` | 공통 틀, `lang="ko"`, 머리글(주소를 읽어 Suspense 안), 제목 틀 `%s · AI Thinking Archive` |
| `src/app/page.tsx`, `home.module.css` | 홈 (로그인 여부로 두 갈래). 개수·소개 문장은 `src/lib/home.ts` |
| `src/components/SiteHeader.tsx` | 머리글 막대 |
| `src/app/login/page.tsx`, `LoginCard.tsx`, `login.module.css` | 로그인 화면 (#30) |
| `src/lib/import.ts` | md 파일 불러오기 (#31): 확장자·크기 검사, UTF-8/CP949 해독, CRLF→LF, Front Matter 떼기, `# 제목` 찾기, sql은 쿼리 틀에 넣기 |
| `src/lib/slug.ts` | 편집기의 공개 주소 미리보기. 서버 `PublicDocumentKeys.slugOf`와 같은 규칙(테스트도 같은 사례). 서버 규칙을 바꾸면 여기도 바꾼다 |
| `src/lib/session.ts` | 로그인 상태(`/api/auth/me`)를 한 번 불러 여러 화면이 같이 쓴다(`useSession`), 로그아웃 |
| `src/lib/login.ts` | 로그인 시작 경로 상수 (서버 화면에서도 쓰려고 hook 없는 파일에 둔다), 로그인 뒤 돌아갈 경로(`safeReturnPath`, `rememberReturnPath`, `takeReturnPath`, `startLogin`, #38) |
| `src/lib/auth-events.ts` | API 401 알림 통로 (`api.ts` → `session.ts`, #38) |
| `src/lib/draft.ts` | 저장하지 못한 입력을 이 탭(sessionStorage)에 보관 (#38) |
| `src/components/SessionNotice.tsx` | 로그인이 끝났을 때 머리글 아래 공통 안내, 다시 로그인 뒤 원래 화면으로 (#38) |
| `src/components/ui/LoginRequired.tsx` | 로그인 필요·끝남 안내 (`parts.tsx`가 다시 내보냄, 브라우저 부품) |
| `src/lib/time.ts`, `src/components/ui/Time.tsx` | 시각 표시: 목록은 상대 시각("3시간 전", 마우스를 올리면 정확한 시각), 문서 화면은 정확한 시각(#25). 브라우저 지역 시각으로 그린다 |
| `src/components/ui/parts.tsx`, `ui.module.css` | 공통 부품: 유형·공개 범위 표시, Tag 칩, 상자, 빈 화면 안내, 안내 띠, 제목 줄, 로그인 필요 안내, 버튼 클래스 |
| `src/components/ui/Icon.tsx` | 직접 그린 SVG 아이콘과 로고 마크(가지 모양). 아이콘 패키지 없음 |
| `src/components/ui/ConfirmDialog.tsx` | 공개·공개 해제·보관·Re-index 확인 창(`<dialog>`) |
| `src/components/DocumentList.tsx` | 홈·공개 목록이 같이 쓰는 목록 |
| `src/components/DocumentPanel.tsx` | 문서 하나(정보 띠, 본문, 동작 버튼). 작업 화면 미리보기와 문서 화면이 같이 쓴다 |
| `src/app/documents/page.tsx`, `workspace.module.css` | 세 칸 작업 화면 |
| `src/app/documents/**/page.tsx` | 새 문서. 상세·편집은 Suspense로 감싼 껍데기 |
| `src/app/p/PublicRail.tsx`, `public.module.css` | 공개 화면 왼쪽 칸 |
| `src/app/p/[key]/page.tsx` | 공개 문서 (서버에서 Spring Boot 공개 API를 부른다) |
| `src/proxy.ts` | `/p/:key`만: 정식 주소가 아니면 301, 없거나 비공개면 404 (Next.js 16의 proxy = 옛 middleware) |
| `src/components/Markdown.tsx` | **렌더링·정제 컴포넌트 하나.** 내 문서·공개·미리보기가 같이 쓴다 (D021) |
| `src/components/TagCloud.tsx` | Tag 모아보기 (링크 방식 `/p`, 버튼 방식 `/documents`) |
| `src/app/p/page.tsx` | 공개 목록 (서버에서 공개 목록·Tag API를 부른다) |
| `src/app/admin/page.tsx` | 관리 상태 화면 |
| `src/app/admin/DocumentTypesAdmin.tsx` | 문서 유형 관리 (D033) |
| `src/lib/document-types.ts` | 유형 목록을 한 번 받아 나눠 쓰는 hook(`useDocumentTypes`), 바꾼 뒤 다시 받기 (D033) |
| `src/lib/search.ts` | 검색 안내 문장, 1글자 검색어 미리 안내 (D025) |
| `src/components/DocumentForm.tsx` | 유형별 폼, Tag, 테이블 이름 후보, 원문|미리보기, 본문 크기, 저장·공개, 409 안내 |
| `src/components/DocumentDetail.tsx`, `DocumentEdit.tsx` | 상세·편집 화면 본체 |
| `src/lib/api.ts` | 브라우저용 API 함수, CSRF 헤더, `ApiError` |
| `src/lib/backend.ts` | 서버용 공개 API 호출 (쿠키 없이) |
| `src/lib/documents.ts` | 유형 표시 이름·본문 틀·고를 수 있는 유형·기본 유형 찾기(D033), Tag 개수 안내, sql 블록 추출 |
| `src/lib/public-key.ts` | `/p/` 주소에서 id 꺼내기, 301 판단 |
| `vitest.config.mts`, `src/**/*.test.ts(x)` | 테스트 |

### Markdown 렌더링·정제 (D021, SEC-05, T-14)

- `skipHtml`: Markdown 안의 생 HTML(`<script>`, `<img onerror>`, `<iframe>` 등)은 그리지 않는다.
- `rehype-sanitize`(GitHub 허용 목록) → `rehype-highlight` 순서. 반대면 정제가 색상 클래스를 지운다.
- 주소: `safeUrl()`이 `http`, `https`, `mailto`, 상대 경로, `#`만 남긴다. `javascript:`, `data:`, `vbscript:`, `//다른-사이트`는 빈 주소가 된다.
- 제목·Tag·요약은 React 기본 escape로 글자 그대로 보인다(`DocumentList`, `TagChips` 등, `Markdown.test.tsx`가 확인).
- HTML 문자열과 `dangerouslySetInnerHTML`은 쓰지 않는다.
- 코드 색은 `globals.css`의 `--hl-*` 변수와 `.hljs-*` 클래스.

### 문서 화면 (D017)

- **유형은 DB 공통코드다(D033).** 목록·표시 이름·본문 틀은 `GET /api/document-types`로 받고 화면 코드에 목록을 두지 않는다. 공개 화면은 비로그인이라 이 API 대신 응답의 `typeName`을 쓴다.
- 고를 수 있는 유형: `useYn = Y` + 고치는 문서의 지금 유형(사용 중지여도 "· 사용 중지"로 남김, R-4). 새 문서의 기본 유형은 `Y` 중 순서가 가장 앞(R-3). 목록을 받기 전에는 저장 버튼이 막힌다.
- 새 문서에서 유형을 고르면, 본문이 비어 있거나 이전 유형의 틀 그대로일 때 새 틀을 넣는다. 틀은 관리 화면에서 바꾼다(기본 `query` 틀: `# Summary` / `# Query` / ```` ```sql ````).
- 유형별 색·아이콘은 기본 4개만 있고 다른 유형은 기본 색·문서 아이콘이다. `/documents` 거르기는 사용 중 유형 + 문서가 있는 사용 중지 유형을 보인다(R-7).
- "쿼리에서 테이블 이름 찾기": 본문의 ```` ```sql ```` 블록만 모아 `POST /api/tools/sql-tables` → 후보 버튼. 눌러야 Tag에 들어간다.
- Tag가 7개 이상이면 "N개를 지워 주세요" 안내 + 저장 버튼 막힘. 서버도 거부한다.
- 저장 409 → "다른 곳에서 먼저 바뀌었습니다 … 다시 불러오기".
- 저장 500 `index_dirty` → "파일은 저장됐지만 목록·검색에 아직 반영되지 않았습니다 …", `reconcile_required` → "되돌리기도 실패했습니다 … RECONCILE_REQUIRED를 확인" (D026, `apiErrorMessage()`).
- 공개: 확인 창(`ConfirmDialog`) 뒤 `POST .../publish {version, confirm:true}`. 공개 해제·보관도 확인 창 뒤.
- 편집 화면의 [문서 공개하기]는 저장한 문서이고 저장하지 않은 변경이 없을 때만 누를 수 있다(지금 저장된 버전을 공개한다).
- 본문이 1 MiB를 넘으면 저장 버튼이 막힌다(DOC-06, 서버도 거부). 크기에는 Front Matter가 빠져 있어 실제 파일은 조금 더 크다.
- 새 문서는 항상 비공개(서버가 정함).
- **md 파일 불러오기 (#31):** `.md`·`.sql`·`.txt`(1 MiB까지)를 **브라우저가 읽어** 본문에 넣는다. 파일은 서버로 가지 않고, 저장은 [저장하기]로 지금과 같은 검사를 거친다. UTF-8이 아니면 CP949로 읽는다(`docs/reference/sql.md`가 CP949). 맨 위 Front Matter는 뗀다(서버가 만든다, D017). 제목 칸이 비었고 첫 줄이 `# 제목`이면 제목을 채운다. `.sql`은 `query` 유형의 본문 틀 안 빈 ```` ```sql ```` 블록에 넣는다. 틀에 그 블록이 없으면 틀 끝에 붙인다(쿼리가 사라지지 않게, D033 R-2). 새 문서이고 `query`가 사용 중이면 유형을 `query`로 바꾼다. 편집 화면은 유형을 바꾸지 않는다. 본문이 있으면 덮어쓸지 확인 창으로 묻는다.
- 편집 화면의 제목 아래에 "공개하면(예상): /p/{slug}-{id앞8}"을 보인다. 실제 주소는 서버가 정하고, 짧은 id가 겹치면 전체 UUID가 된다(D016). 공개 문서는 제목을 바꾸지 않았으면 실제 주소를 보인다.
- **화면 상태 보존(Next.js cacheComponents):** 최근 화면 3개는 입력값째 보존된다(Next.js 문서 "Preserving UI state"). 그래서 새 문서는 저장에 성공하면 폼의 `key`를 바꿔 비우고, 편집은 폼의 `key`를 `uuid:version`으로 둬 문서가 바뀌었으면 새 값으로 다시 만든다. 저장하지 않고 다른 화면에 다녀오면 쓰던 내용은 남는다. 새 화면에 입력 폼을 만들 때도 같은 점을 본다.

### 화면 모양 (#25, D022)

- 색·크기는 `globals.css` 변수만 바꾸면 모든 화면에 반영된다. 밝은 색은 Cobalt Archive 시안, 어두운 색은 같은 계열로 따로 정했다(시안에 없음).
- 글꼴은 시스템 글꼴이다. 시안 글꼴(Space Grotesk 등)은 한글이 없고 외부 파일이 필요해 쓰지 않았다.
- 화면 폭 기준: 작업 화면 1100px(미리보기 칸), 머리글 760px(☰ 메뉴), 편집 1000px(좌우 → 탭), 공개 900px(왼쪽 칸이 아래로).

### 공개 페이지와 주소 (D016)

1. `src/proxy.ts`가 `/p/{key}`의 끝에서 id(8자리 또는 전체 UUID)를 꺼내 Spring Boot 공개 API를 부른다.
2. 없거나 비공개 → **404** (여기서 정한다. 페이지는 Suspense로 나눠 보내서 상태 코드가 먼저 200으로 나가기 때문).
3. 요청 경로 ≠ API의 `path` → **301** 정식 주소로.
4. 같으면 페이지가 다시 API를 불러 그린다(요청당 Spring Boot 호출 2번).

### 로그인·로그아웃 (D013)

- 로그인: `<a href="/api/auth/oauth2/authorization/github">` 페이지 이동. fetch로 부르지 않는다(GitHub로 가는 302를 브라우저가 따라가야 한다).
- 로그아웃: `XSRF-TOKEN` 쿠키 값을 `X-XSRF-TOKEN` 헤더에 넣어 `POST /api/auth/logout`. 쿠키는 `/api/auth/me` 응답이 만든다.
- 로그인 여부 판단과 거부는 모두 Spring Boot가 한다. 화면은 결과만 보여 준다(ARC-08).

### 로그인이 끝났을 때 (#38, D014)

세션은 요청이 없으면 `SESSION_TIMEOUT`(기본 30분) 뒤에, 또는 backend를 다시 시작하면 끝난다(D014).

1. **401 한곳에서:** `lib/api.ts`의 `request()`가 401을 받으면 CSRF 쿠키를 지우고 `auth-events`로 알린다. `session.ts`는 **로그인했던 상태였을 때만** 로그아웃 상태 + "끝남"으로 바꾼다(처음부터 비로그인인 방문자에게는 "끝났습니다"를 보이지 않는다). 머리글은 로그아웃 상태로, 홈은 방문자 화면으로 바뀐다.
2. **공통 안내:** 머리글 아래 `SessionNotice` "로그인이 끝났습니다 … [다시 로그인]". 목록·문서 보기·편집·관리 화면의 `LoginRequired`도 "로그인이 끝났습니다 / 다시 로그인"으로 바뀐다. "HTTP 401"은 보이지 않는다(`apiErrorMessage`도 401을 안내 문장으로).
3. **다시 로그인 뒤 원래 화면으로:** [다시 로그인]·[로그인]은 지금 경로를 이 탭 sessionStorage(`tkik001.returnTo`, 10분)에 적고 OAuth 경로로 간다. 서버는 고정 주소 `/`로 돌려보낸다(D013 그대로). `SessionNotice`가 로그인을 확인하면 적어 둔 경로로 `router.replace`. **같은 사이트의 화면 경로만** 받는다: `/`로 시작, `//`·`/\` 아님, 제어문자 없음, URL로 풀어 같은 origin, `/api/`·`/login` 아님(`safeReturnPath`, SEC-04).
4. **쓰던 내용 보관:** 편집·새 문서 저장이 401이면 제목·유형·요약·Tag·본문을 sessionStorage(`tkik001.draft.<uuid|new>`)에 넣는다(Sun&Moon 2026-12-03: 탭을 닫으면 사라지는 쪽). 다시 로그인해 그 화면이 새로 열리면 "저장하지 못한 내용이 있습니다(시각 보관). [불러오기] [버리기]". 불러오기는 폼에만 넣고 저장은 사람이 누른다. 저장 성공·버리기·불러오기에서 지운다.
5. **CSRF:** 다시 로그인하면 서버가 토큰을 바꾼다. 401 때 쿠키를 지우고, GET이 아닌 요청이 403이면 `/api/auth/me`로 토큰을 새로 받아 **한 번만** 다시 보낸다.
6. **하지 않는 것:** 끝나기 전 알림, 세션을 늘리는 주기 요청(Sun&Moon 2026-12-03, D014의 시간 제한을 지킨다).

**log와 감사 기록 (TKIK001-D035):**
- 시스템 log: 브라우저 콘솔 `[session] expired path=<API 경로>`(쿼리 문자열 없음). backend는 지금처럼 401 요청마다 경로·상태를 남긴다. 보관한 입력(제목·본문)은 log에 넣지 않고 서버로 보내지 않는다.
- 감사 기록: 남기지 않는다. 데이터를 바꾸지 않고, 보관한 입력은 다시 저장할 때 지금처럼 `DOCUMENT_UPDATED`/`CREATED`로 남는다. 로그인·세션 종료 기록은 "감사 기록 보강" 후보(다음 issue).
| `Dockerfile` | 빌드·실행 이미지 (실행은 `node` 사용자) |

## 실행 방법

서버에 직접 설치한 Node.js는 쓰지 않는다. 모두 컨테이너 안에서 한다.

```bash
docker compose build frontend
docker compose up -d --wait            # mysql → backend → frontend 순서, healthy까지 대기
docker compose logs -f frontend

# lint와 타입 검사 (컨테이너 안)
docker run --rm -u "$(id -u):$(id -g)" -e HOME=/tmp -v "$PWD/src/frontend:/work" -w /work node:24-slim \
  sh -c 'npx eslint . && npx tsc --noEmit'

# 테스트 (컨테이너 안, D023). 약 4초
docker run --rm -u "$(id -u):$(id -g)" -e HOME=/tmp -v "$PWD/src/frontend:/work" -w /work node:24-slim \
  sh -c 'npm test'
```

- 의존성을 처음 받을 때: 위 명령 대신 `sh -c 'npm ci'`.
- 브라우저로 볼 때: VS Code Remote의 포트 전달로 dell-debian의 `127.0.0.1:3000`을 연다. 이 포트는 nginx이고, nginx가 Next.js로 넘긴다(TKIK001-D031, `docs/design/dev-environment.md`). Next.js에 직접 닿는 포트는 `127.0.0.1:3001`(서버 안 확인용)이다.

## 설정

| 이름 | 위치 | 설명 |
|---|---|---|
| `BACKEND_URL` | 이미지 빌드 인자 (`docker-compose.yml`) | rewrites 대상. 기본 `http://backend:8080`. **빌드 때 정해지므로 바꾸면 이미지를 다시 빌드한다** |
| `NEXT_PORT` | `.env` | 호스트 포트. 기본 3001, `127.0.0.1`에만 열림. 브라우저는 nginx(3000)를 거친다(D031) |
| `HOSTNAME`, `PORT` | Dockerfile | 컨테이너 안에서 `0.0.0.0:3000` |

비밀값은 없다.

## Log

- 표준 출력 + 파일 `${ARCHIVE_DATA_DIR}/logs/frontend/app.log`. Next.js에 파일 기능이 없어 시작 명령(`docker-compose.yml`의 `frontend.command`)이 `tee`로 복사한다. 파일에 쓸 수 없으면 기동하지 않는다(backend와 같음). 날짜별 나누기·10일 보관은 logrotate 컨테이너가 한다(TKIK001-D034, `docs/design/dev-environment.md` "Log").
- 서버 쪽 log(`[proxy]`, `[public]`)에는 검색어·쿼리 문자열을 넣지 않는다. 브라우저 쪽 `[api]` log는 브라우저 콘솔에만 남는다.
- nginx log: 표준 출력 + `logs/nginx/access.log`(끝에 요청 번호 `rid=`), `logs/nginx/error.log`(수준은 `.env`의 `NGINX_ERROR_LOG_LEVEL`). nginx는 `X-Request-Id`를 만들어 뒤로 넘긴다(클라이언트 값은 덮어씀).
- 보기: `docker compose logs frontend`
- 시작: `▲ Next.js 16.4.6`, `✓ Ready`.
- 브라우저 쪽 실패는 화면과 브라우저 콘솔(`[session] me failed`, `[session] logout failed`, `[session] expired path=...`(#38), `[api] POST /api/... -> HTTP 409 version_conflict`)에 남는다.
- 공개 페이지: `[proxy] public page status=301 id=...`, `[proxy] public page status=404`, `[proxy] public page backend error`. 제목·본문은 남기지 않는다.
- **부족한 점:** Next.js production 서버는 화면 요청마다 log를 남기지 않는다. `/api/*`는 backend 요청 log에, 공개 페이지 301·404는 위 proxy log에 남지만, 그 밖의 화면 요청(`/documents` 등) 결과는 남지 않는다(code-standards §1). 이 화면들은 브라우저에서 API를 부르므로 결과는 backend log로 확인한다.

## 자주 고칠 곳

| 이런 요구 | 볼 곳 |
|---|---|
| API 주소나 넘기는 경로를 바꾸고 싶다 | `next.config.ts`의 `rewrites`, `docker-compose.yml`의 `BACKEND_URL` |
| 첫 화면 내용·개수·소개 문장 | `src/app/page.tsx`, `src/lib/home.ts` |
| 로그인 표시·버튼, 메뉴 | `src/components/SiteHeader.tsx` |
| 로그인 화면 문구 | `src/app/login/LoginCard.tsx` |
| 버튼·표시·Tag·상자 모양 | `src/components/ui/ui.module.css` |
| 아이콘·로고 | `src/components/ui/Icon.tsx` |
| 다른 POST 요청을 만들 때 CSRF 헤더 | `src/lib/api.ts`의 `request()`가 붙인다 |
| CSP(허용 출처) | `next.config.ts`의 `CONTENT_SECURITY_POLICY` (D030. 외부 스크립트·폰트를 쓰려면 여기를 바꿔야 한다) |
| 색·글꼴·간격 | `src/app/globals.css`의 변수 (D022) |
| 렌더링 허용 범위(링크 주소, HTML) | `src/components/Markdown.tsx` + `Markdown.test.tsx` (T-14. 바꾸면 테스트도) |
| SQL 색 | `globals.css`의 `--hl-*` / `.hljs-*` |
| 유형 추가·이름·본문 틀·순서·사용 중지 | 코드가 아니라 관리 화면(`/admin`)의 "문서 유형" (D033) |
| 유형별 색·아이콘 (기본 4개) | `ui.module.css` 등 CSS 4곳의 `.thought` 등, `lib/documents.ts`의 `STYLED_TYPES` |
| 공개 확인 문장 | `src/lib/documents.ts`의 `PUBLISH_CONFIRM` |
| 저장 실패 안내 문장 | `src/lib/documents.ts`의 `apiErrorMessage()` |
| 검색 안내 문장 | `src/lib/search.ts` |
| 공개 주소 301·404 | `src/proxy.ts`, `src/lib/public-key.ts` |
| 공통 틀·언어·제목 | `src/app/layout.tsx` |

## 의존하는 것

- backend (`docker-compose.yml`의 `backend`, healthy가 된 뒤 시작)
- 이미지: `node:24-slim`
- Spring Boot 공개 API (`/api/public/documents/{id}`, `/api/public/documents`, `/api/public/tags`), 문서 API (`/api/documents/**`), 테이블 후보 API (`/api/tools/sql-tables`)
- npm registry (빌드 시)
