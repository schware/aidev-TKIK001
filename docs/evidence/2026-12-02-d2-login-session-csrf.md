# D2 GitHub 로그인(소유자만)·bootstrap·세션·CSRF 확인

- 확인: 2026-12-02, AI Agent (claude_code), drafted_by: ai_agent
- 환경: dell-debian, Docker 29.9.2 / Compose v5.6.1, Spring Boot 4.2.0 / Spring Security 7.2.0, Testcontainers 2.0.5 (MySQL 8.4), Next.js 16.4.6
- 관련: AUTH-01, AUTH-02, AUTH-04, AUTH-05, AUTH-08, SEC-03, SEC-04, T-02, T-03, T-05, T-06, TKIK001-D013, D014, D015, 이슈 schware/aidev-TKIK001#3

## 1. 자동 테스트

```bash
src/backend/scripts/gradle.sh --with-docker test
```

- `BUILD SUCCESSFUL in 2m 46s`, 테스트 61개, 실패 0 (`build/test-results/test/*.xml` 집계)
- Testcontainers MySQL 8.4 시작 14초 (tmpfs)
- 아래 "실패와 조치"의 log·403 수정 뒤 다시 실행: `BUILD SUCCESSFUL in 3m 7s`, 61개, 실패 0

| 테스트 ID | 테스트 | 결과 |
|---|---|---|
| T-02 | `OwnerOnlyOAuth2UserServiceTest.t02_nonOwnerIsRejectedAndNoUserRowIsCreated` — 소유자가 아닌 GitHub id → `not_owner`, 사용자 행 수 그대로, 그 id의 행 없음 | 통과 |
| T-02 | `nonOwnerIsRejectedEvenWhenTableIsEmpty` — 테이블이 비어 있어도 다른 계정이 첫 사용자가 되지 않음 | 통과 |
| AUTH-02 | `ownerWithoutRowIsRejectedAndLoginDoesNotCreateRow` — 소유자라도 행이 없으면 로그인으로 만들지 않음 | 통과 |
| AUTH-01 | `activeOwnerIsAcceptedByNumericIdAndOnlyLoginNameIsUpdated` — 숫자 id가 principal 이름, 로그인명만 갱신, GitHub 응답의 `role`·`site_admin`은 권한에 쓰이지 않음 | 통과 |
| AUTH-01 | `userInfoWithoutNumericIdIsRejected` — id가 숫자가 아니면 거부 | 통과 |
| AUTH-04 | `disabledOwnerIsRejected` — `DISABLED` 소유자 로그인 거부 | 통과 |
| T-03 | `SecurityTest.t03_disabledOwnerWithExistingSessionIsRejected` — 로그인된 세션이라도 DB 상태가 `DISABLED`면 `/api/auth/me`, `/api/documents` 모두 401 | 통과 |
| T-03 | `t03_sessionOfDeletedUserIsRejected` — 사용자 행이 없어진 세션 401 | 통과 |
| T-05 | `t05_logoutWithoutCsrfHeaderIsRejected`, `t05_logoutWithWrongCsrfHeaderIsRejected` — CSRF 헤더 없음/틀림 → 403 | 통과 |
| T-05 | `t05_loginStartUsesConfiguredCallbackAndIgnoresRedirectParameter` — `redirect_uri=http://evil.example` 등을 넣어도 GitHub로 가는 `redirect_uri`는 설정값 그대로 | 통과 |
| T-05 | `t05_callbackWithoutStartedLoginGoesToFixedDeniedPage` — 시작하지 않은 callback → 고정 주소 `/?login=denied` | 통과 |
| T-06 | `BootstrapAdminInitializerTest` 4개 — 빈 테이블이면 소유자 ADMIN/ACTIVE 하나만, `DISABLED` 소유자를 다시 켜지 않음, 다른 행이 있으면 만들지도 승격하지도 않음, 두 번 실행해도 하나 | 통과 |
| T-06 | `SecurityTest.t06_requestParametersDoNotGrantLoginOrAdmin` — `githubId`·`role=ADMIN`·`authenticated=true` 파라미터로 로그인·권한을 얻지 못함 | 통과 |
| — | `anonymousRequestToProtectedApiGets401NotLoginRedirect`, `logoutWithCsrfSucceeds`, `activeOwnerSessionIsAuthenticated`, `anonymousMeSaysNotAuthenticatedAndIssuesCsrfCookie` | 통과 |

## 2. Compose 환경에서 Next.js 경유 확인

```bash
docker compose build backend frontend
docker compose up -d --wait          # 셋 다 Healthy
```

| 확인 | 결과 |
|---|---|
| 빈 사용자 테이블에서 시작 | log `bootstrap admin created (users table was empty)`. 사용자 1명, `ADMIN`, `ACTIVE`, GitHub ID가 `.env`의 `BOOTSTRAP_ADMIN_GITHUB_ID`와 같음 |
| `GET :3000/api/auth/me` (비로그인) | 200 `{"authenticated":false,...}`, `Set-Cookie: XSRF-TOKEN=...; Path=/` (HttpOnly 아님) |
| `GET :3000/api/auth/oauth2/authorization/github?redirect_uri=http://evil.example` | 302 → `https://github.com/login/oauth/authorize?...&scope=read:user&redirect_uri=http://localhost:3000/api/auth/login/oauth2/code/github&code_challenge_method=S256`. `evil.example` 없음 |
| 위 응답의 세션 쿠키 | `ARCHIVE_SESSION=...; Path=/; HttpOnly; SameSite=Lax` (`Secure` 없음, D004) |
| `GET :3000/api/auth/login/oauth2/code/github?code=x&state=y` | 302, `Location: /?login=denied` (상대 주소, 내부 주소 노출 없음) |
| `POST :3000/api/auth/logout` CSRF 헤더 없음 (비로그인) | 403 (아래 "실패와 조치" 3 이후) |
| 같은 요청에 `X-XSRF-TOKEN` 헤더 | 204 |
| `GET :3000/api/documents` (비로그인) | 401 |

- 쿠키·토큰 값은 이 기록에 적지 않았다.

## 3. 브라우저 확인 (Sun&Moon)

아래는 실제 GitHub 계정과 브라우저가 필요해 AI Agent가 확인하지 못했다. Sun&Moon이 확인하면 결과를 채운다.

| 확인 | 결과 |
|---|---|
| 첫 화면 "API 연결됨" 문구 (D1 남은 확인) | 확인. "API 연결됨 — archive-api 0.0.1-SNAPSHOT, DB 스키마 v1" (Sun&Moon, 2026-12-02) |
| 소유자 계정으로 GitHub 로그인 → "로그인됨 — 이름 (ADMIN)" | 확인. "로그인됨 — schware (ADMIN)" (Sun&Moon, 2026-12-02). backend log `login accepted githubId=... role=ADMIN` |
| 로그아웃 버튼 → 로그인 링크로 돌아감 | 확인. 화면이 "GitHub로 로그인"으로 바뀜 (Sun&Moon, 2026-12-02) |
| 소유자가 아닌 GitHub 계정 → "로그인이 거부되었습니다" (T-02 실제 화면, 다른 계정이 있을 때만) | 미확인. 자동 테스트(T-02)로만 확인 |

## 실패와 조치

- 첫 테스트 실행: 컨텍스트 로드 실패 21개. 원인: `BootstrapAdminInitializer`에 생성자가 둘이라 Spring이 고르지 못함. 생성자를 하나로 줄였다.
- 두 번째 실행: 1개 실패, 9분 43초. 원인 (1) 테스트가 디코딩된 `redirect_uri`를 인코딩된 값과 비교함 — 테스트 수정. (2) Testcontainers MySQL이 디스크에서 2분 안에 뜨지 못해 두 번 실패 후 세 번째에 79초 — 데이터를 tmpfs에 두고, 컨테이너를 테스트 JVM 하나에서 공유하고, 대기 시간을 5분으로 늘림. 이후 14초에 시작, 전체 2분 46초.
- frontend lint: `react-hooks/set-state-in-effect` 오류 — effect 안의 동기 setState를 비동기 결과 처리 안으로 옮겼다.
- 요청 log 누락: 브라우저 로그아웃 뒤 backend 요청 log에 `/api/auth/logout`이 없었다. 원인: 요청 log 필터가 Spring Security 뒤에서 돌아, Security가 직접 끝내는 요청(로그인 시작·callback, 로그아웃, 401·403)이 남지 않았다. 조치: `RequestLoggingFilter`를 `@Order(HIGHEST_PRECEDENCE)`로. 확인: 네 경로 모두 log에 남고, callback의 `code`·`state` 값은 log에 없음(검색 0건).
- 응답 401 ≠ log 403: CSRF 없는 비로그인 로그아웃이 log에는 403, 브라우저에는 401이었다. 원인: 403을 `sendError`로 보내 `/error`로 넘어갔고, `/error`가 로그인을 요구해 401로 바뀌었다(MockMvc 테스트는 `/error` 단계를 거치지 않아 잡지 못함). 조치: 403을 상태만 정해 바로 응답, `/error`는 `permitAll`. 확인: 응답 403, log 403. CSRF 있으면 204, 비로그인 `/api/documents`는 401 그대로.
