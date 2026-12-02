# D6 Tag 모아보기·Tag 검색·제목/요약 검색, 비로그인 공개 목록 확인

- 확인: 2026-12-02, AI Agent (claude_code), drafted_by: ai_agent
- 환경: dell-debian, Spring Boot 4.2.0, MySQL 8.4 (`ngram_token_size=2`), Next.js 16.4.6, Vitest 5.1.2
- 관련: SRCH-01, SRCH-02, SRCH-03, STO-06, T-10, T-28, TKIK001-D017, D024, D025, 이슈 schware/aidev-TKIK001#11

## 1. 결정 전 실험 (D025 근거)

개발 MySQL에 임시 DB `ft_probe`를 만들어 ngram Full-text 동작을 확인하고 지웠다. 결과는 TKIK001-D025 배경 표에 있다. 요약: `ORDER_ITEM`·`sql-tuning`·`dbo.Orders`·`튜닝`은 정확히 찾고, 띄어쓰기 검색은 OR라 지저분하며, 1글자는 찾지 못한다.

## 2. Spring Boot 자동 테스트

```bash
src/backend/scripts/gradle.sh --with-docker test
```

- `BUILD SUCCESSFUL in 2m 15s`, 테스트 166개(기존 150 + 16), 실패 0

| 테스트 ID | 테스트 | 결과 |
|---|---|---|
| D017 | `DocumentSearchTest.ownerTagSearchMatchesWholeTagOnlyIgnoringCase`: `ORDER_ITEM` Tag 검색에 `order_item`은 걸리고 `ORDERXITEM`은 안 걸림(LIKE `_` 이스케이프), `dbo.Orders` | 통과 |
| D025 | `ownerTextSearchRequiresAllWordsAndSeesPrivate`: `주문 튜닝`은 두 단어 모두 든 문서만, `인덱스 이유` 정확히 1건, 소유자는 비공개도 찾음 | 통과 |
| SRCH-01 | `searchDoesNotSeeOtherOwnersDocuments`: 다른 소유자의 공개 문서도 내 검색·Tag 개수에 안 들어옴 | 통과 |
| SRCH-03 | `srch03_bodyIsNotSearched`: 제목·요약·Tag에 없는 단어(`SELECT`)는 0건 | 통과 |
| SRCH-02 | `ownerTagCountsIgnoreCase`: `ORDER_ITEM`/`order_item`을 한 Tag로 2건, 표기는 먼저 만든 문서 것 | 통과 |
| D025 | `invalidSearchInputGets400`: 1글자, 101자, `a..b` Tag → 400 (소유자·공개 모두) | 통과 |
| T-28 | `t28_archivedDocumentsAreNotListedOrCounted`: 인덱스에서 빠진 문서는 목록·Tag 개수에 없음 | 통과 |
| T-10 | `t10_publicListShowsOnlyPublicAndNoPrivateTraces`: 공개 목록에 공개 문서만, 응답에 `body`·`scope`·`ownerGithubId` 없음, 비공개 제목·Tag·UUID·소유자 ID 없음 | 통과 |
| T-10 | `t10_publicSearchAndTagFilterNeverReturnPrivate`: 비공개에만 있는 단어·Tag로 검색하면 0건 | 통과 |
| T-10 | `t10_publicTagCountsIgnorePrivateDocuments`: 같은 Tag가 비공개 문서에 있어도 공개 개수는 공개 문서만 | 통과 |
| D016 | `publicListPathsUseCanonicalIds`: 목록의 `id`·`path`가 정식 주소 | 통과 |
| D025 | `SearchQueryTest` 5개: 단어별 `+"단어"`, 명령 글자 제거, 1글자 제외·전부 1글자면 400, 빈 값은 검색 안 함, 100자·5단어 상한 | 통과 |
| AUTHZ-03 | `DocumentAccessTest.t01_*`: 목록 GET이 열린 뒤에도 `POST /api/public/documents`, `POST /api/public/tags`, 비로그인 `GET /api/documents/tags`는 401 | 통과 |

## 3. Next.js 자동 테스트

- `Tests 20 passed (20)` (기존 16 + `TagCloud` 3 + 검색 안내 1). `tsc`, `eslint` 오류 없음.
- `TagCloud`: Tag 이름 escape, 버튼 선택·해제, 링크 주소.

## 4. Docker 실제 환경 (Next.js 경유, 비로그인)

개발 DB에 합성 문서 2건(공개 1: Tag `ORDER_ITEM`·`sql-tuning`, 요약 "주문 쿼리 튜닝" / 비공개 1: Tag `order_item`·`secret-tag`, 요약 "비밀 튜닝 계획")을 넣고 확인한 뒤 지웠다. 넣기 전과 지운 뒤 문서 수 0.

| 요청 | 결과 |
|---|---|
| `GET /api/public/tags` | `ORDER_ITEM` 1, `sql-tuning` 1. 비공개의 `order_item`·`secret-tag`는 세지 않음 |
| `GET /api/public/documents?q=튜닝` | 공개 문서 1건만 |
| `GET /api/public/documents?q=비밀` | 0건 |
| `GET /p?tag=ORDER_ITEM` | 200, 공개 문서 1건, 비공개 흔적 0건 |
| `GET /p` | 비공개 흔적(`Secret`, `secret-tag`, `비밀`) 0건 |
| `GET /p?q=뷰` | "검색어를 확인해 주세요. 2글자 이상 단어로, 100자·5단어까지 찾을 수 있습니다." |

### 실패와 조치

- 처음 합성 문서를 `mysql` 명령으로 넣을 때 문자셋을 지정하지 않아 한글이 깨진 채 저장됐고, `튜닝` 검색이 0건이었다. 앱 문제가 아니라 확인 방법의 문제였다. `--default-character-set=utf8mb4`로 다시 넣어 확인했다.
- 검색어 400일 때 화면에 서버의 영어 문장이 그대로 나왔다. 한국어 안내(`SEARCH_REJECTED`)로 바꿨다.

## 5. 남은 것

- D5 브라우저 확인(`2026-12-02-d5-publish-screens.md` 4절)과 D6 화면 확인(`/documents` 검색·Tag, `/p`)은 Sun&Moon의 GitHub 로그인이 필요하다. 개발 DB에는 아직 실제 문서가 없다.
- 검색 품질 측정(SRCH-04, T-29 20쿼리)은 D14.
- Week 2 Exit Gate의 "모든 읽기·검색 경로에 owner/scope 필터"는 이번 범위에서 자동 테스트로 확인했다. Re-index(IDX-04)는 D9.
