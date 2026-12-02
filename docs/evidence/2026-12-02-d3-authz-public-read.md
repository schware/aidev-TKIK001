# D3 서버 인가: 접근 행렬과 공개 문서 읽기 확인

- 확인: 2026-12-02, AI Agent (claude_code), drafted_by: ai_agent
- 환경: dell-debian, Spring Boot 4.2.0 / Spring Security 7.2.0, Testcontainers 2.0.5 (MySQL 8.4), Next.js 16.4.6 (D2 증거와 같은 환경)
- 관련: AUTHZ-01, AUTHZ-02, AUTHZ-03, ARC-03, ARC-04, AUTH-04, T-01, T-07, T-09, TKIK001-D005, D016, 이슈 schware/aidev-TKIK001#5
- 범위: 공개 API는 메타데이터만 준다. 본문은 D4에서 더한다(Sun&Moon 선택 A, 2026-12-02).

## 1. 자동 테스트

```bash
src/backend/scripts/gradle.sh --with-docker test
```

- `BUILD SUCCESSFUL in 1m 36s`, 테스트 77개(기존 61 + 새로 16), 실패 0 (`build/test-results/test/*.xml` 집계)

| 테스트 ID | 테스트 | 결과 |
|---|---|---|
| T-01 | `DocumentAccessTest.t01_anonymousIsBlockedEverywhereExceptPublicRead`: 비로그인 요청 14개(문서 목록·상세·생성·수정·공개 범위·삭제, 검색, Tag, Re-index, 공개 경로의 POST·DELETE·목록·하위 경로)를 CSRF 토큰을 붙여 보내도 모두 401이고, 응답에 비공개 제목·Tag가 없다 | 통과 |
| T-01 | `t01_anonymousCanReadPublicDocument`: 비로그인으로 공개 문서를 읽으면 200 | 통과 |
| T-07 | `t07_publicReadReturnsOnlyAllowedFieldsAndCanonicalPath`: 응답이 `id`·`slug`·`path`·`title`·`type`·`tags`이고 `ownerGithubId`·`scope`·`filePath`가 없다. 앞 8자리가 같고 더 먼저 만든 비공개 문서의 UUID·제목·Tag·소유자 ID가 응답에 없다 | 통과 |
| T-07 | `t07_privateAndMissingAndMalformedGetSame404`: 비공개 UUID, 없는 UUID, 없는 짧은 id, 대문자 id가 모두 같은 404 `{"error":"not_found"}` | 통과 |
| T-07 | `t07_loggedInOwnerAlsoGets404ForPrivateOnPublicApi`: 소유자로 로그인해도 공개 API로 비공개 문서를 읽으면 404 | 통과 |
| D016 | `d016_shortIdClashGoesToEarliestAndLaterUsesFullUuid`: 앞 8자리가 겹치면 먼저 만든 문서는 `/p/cccccccc`(한글 제목이라 slug 없음), 나중 문서는 전체 UUID | 통과 |
| D016 | `d016_fullUuidOfFirstDocumentPointsToShortCanonicalId`: 전체 UUID로 불러도 정식 id는 8자리 | 통과 |
| T-09 | `t09_ownerCanReadOwnPrivateDocument`: 소유자는 자기 비공개 문서를 읽을 수 있다 | 통과 |
| T-09 | `t09_anonymousCannotReadPrivateByUuid`: 비로그인으로 비공개 UUID 조회 → 401 | 통과 |
| T-09 | `t09_nonOwnerSessionWithoutUserRowIsRejected`: 사용자 행이 없는 다른 계정 세션 → 401 | 통과 |
| T-09 | `t09_evenAnotherActiveAccountCannotReadOwnersDocument`: (AUTH-02로 생길 수 없는 상황) 다른 `ACTIVE` 계정이 있어도 서로의 문서를 읽으면 404 | 통과 |
| T-09 | `t09_disabledOwnerCannotReadOwnDocument`: `DISABLED` 소유자 → 401 | 통과 |
| D016 | `PublicDocumentKeysTest` 4개: slug(ASCII만, 한글 제거, 60자, 끝 하이픈 없음), id 형식(소문자 8자리·36자만, `%`·`../`·대문자 거부) | 통과 |

T-09의 수정·보관은 D4에서 API를 만들 때 이어서 확인한다. 지금은 해당 경로가 비로그인에 401이라는 것까지(T-01) 확인했다.

## 2. Next.js를 거친 실제 요청 (dell-debian, `docker compose`)

backend 이미지를 다시 빌드하고 `docker compose up -d --wait backend`로 띄운 뒤, 브라우저와 같은 주소 `http://localhost:3000`로 요청했다. 개발 DB에는 문서가 없다.

| 요청 | 응답 |
|---|---|
| `GET /api/public/documents/aaaaaaaa` | `404 {"error":"not_found"}` |
| `GET /api/public/documents/AAAA` | `404 {"error":"not_found"}` |
| `GET /api/documents` | `401` |
| `GET /api/documents/aaaaaaaa-0000-4000-8000-000000000001` | `401` |
| `GET /api/public/documents` | `401` |

backend log (일부):

```text
INFO PublicDocumentController : public document not found
INFO RequestLoggingFilter : method=GET path=/api/public/documents/aaaaaaaa status=404 durationMs=148
INFO RequestLoggingFilter : method=GET path=/api/documents status=401 durationMs=12
```

## 3. 실패와 조치

- 처음 테스트 초안에 `/api/public/documents/bbbb%25`(인코딩된 `%`) 경우를 넣었다. Spring Security의 `StrictHttpFirewall`은 인코딩된 `%`를 400으로 먼저 거절하므로, 404 비교 테스트에서는 빼고 `PublicDocumentKeysTest`에서 `%` 거부를 확인했다. 실행해서 확인한 실패가 아니라 실행 전에 뺀 것이다(가정).

## 4. 남은 것

- 공개 API 본문(`body`)은 D4에서 파일 저장·경로 검증(SEC-05, T-13)과 함께 더한다.
- `/p/{slug}-{id}` 화면과 301 안내는 D5에서 만든다. md 안의 ` ```sql ` 코드 블록 문법 색상도 D5에서 챙긴다(Sun&Moon, 2026-12-02).
- 위험 `high`(로그인 없는 접근, D005)라서 독립 AI 검토(00.common §12.3)가 필요하다.
