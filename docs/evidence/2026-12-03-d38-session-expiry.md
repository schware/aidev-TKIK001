# 로그인이 끝난 뒤 화면 처리 (이슈 #38)

- 작성: 2026-12-03, AI Agent (claude_code), drafted_by: ai_agent
- 기준: `main` `2911d98` + 작업 트리 변경
- 관련 결정: TKIK001-D013(고정 callback, 그대로), D014(세션 시간, 그대로), D035(log·감사 기록 정하기)
- 결정 기록: 만들지 않음. 서버 구조를 바꾸지 않고 화면 안에서 처리했다(돌아갈 경로는 화면이 기억, 서버 리디렉션은 고정 그대로).

## 1. 정한 것 (Sun&Moon, 2026-12-03, 이 프로젝트 채팅)

| 질문 | 답 |
|---|---|
| 쓰던 내용 보관 위치 | sessionStorage (탭을 닫으면 사라짐) |
| 끝나기 전 알림 | 없음. 세션을 늘리는 주기 요청도 없음 |
| log·감사 기록 (D035) | 브라우저 콘솔에 경로만(`[session] expired path=…`), 내용·검색어 없음. 감사 기록 없음 |

## 2. 먼저 확인한 것 (AI Agent, 코드 기준)

- 홈 "아직 문서가 없습니다": 홈은 목록 401이면 빈 목록이 아니라 "목록을 불러오지 못했습니다: HTTP 401"을 보였다(`app/page.tsx`). lenovo는 새로 설치해 문서가 0개였을 가능성이 크다(가정, lenovo backend log `path=/api/documents status=`로 확인 가능).
- 401 처리가 화면마다 달랐다: 목록·보기·편집·관리는 "로그인이 필요합니다", 저장·공개·홈은 "HTTP 401" 그대로. 머리글은 바뀌지 않았다.
- **`SESSION_TIMEOUT`이 compose에서 backend로 넘어가지 않았다.** `.env`에 적어도 적용되지 않았다 → compose에 더함.

## 3. 바꾼 것

- `lib/api.ts`: 401 → CSRF 쿠키 지우기 + 알림. GET 아닌 요청 403 → 토큰 새로 받아 한 번 다시 보내기
- `lib/session.ts`: 로그인했던 상태에서 401이면 로그아웃 상태 + "끝남"(`useSessionExpired`)
- `components/SessionNotice.tsx`(layout): 공통 안내 [다시 로그인], 로그인 뒤 적어 둔 경로로 이동
- `lib/login.ts`: `safeReturnPath`·`rememberReturnPath`·`takeReturnPath`(10분)·`startLogin`
- `components/ui/LoginRequired.tsx`: "로그인이 끝났습니다 / 다시 로그인", 돌아올 경로 기억
- `lib/draft.ts`, `DocumentForm.tsx`: 401이면 보관, 다시 열면 [불러오기]/[버리기], 저장 성공 시 지움
- `lib/documents.ts` `apiErrorMessage`: 401 안내 문장
- `docker-compose.yml`·`.env.example`: `SESSION_TIMEOUT`
- `docs/design/frontend.md`("로그인이 끝났을 때", log·감사 기록), `backend.md` 설정 표

## 4. 확인 결과

| 확인 | 결과 |
|---|---|
| Next.js | `tsc`, `eslint` 통과, 테스트 73개 통과(15개 추가: 돌아갈 경로 검사, 보관, 401 공통 처리, 방문자 제외, 로그인 뒤 이동, CSRF 다시 받기, 폼 보관·불러오기·버리기·성공 시 지움) |
| 바깥 주소 차단(완료 조건) | `//evil.example`, `/\evil.example`, `http(s)://…`, `javascript:`, 탭·줄바꿈 섞인 경로, `/api/…`, `/login` 모두 거부(`session-expiry.test.tsx`). 저장소에 바깥 주소를 직접 넣어도 거부 |
| log에 검색어 없음 | `?q=비밀검색어`로 401이 나도 콘솔 log는 `[session] expired path=/api/documents`뿐(테스트) |
| dell 기동 | `SESSION_TIMEOUT=1m`으로 backend·frontend·nginx healthy, backend 환경 값 `1m` 확인 |
| **브라우저 확인** | **미확인 (Sun&Moon, GitHub 로그인 필요)**: 아래 5절 |

## 5. 브라우저 확인 방법 (dell, Sun&Moon)

1. `SESSION_TIMEOUT=1m docker compose up -d --wait backend` (끝나면 `.env` 값으로 다시: `docker compose up -d --wait backend`)
2. 로그인 → 문서 편집 → 1분 넘게 기다린 뒤 [저장하기] → "로그인이 끝났습니다…보관했습니다" + 머리글 아래 [다시 로그인], 머리글 로그아웃 상태
3. [다시 로그인] → GitHub → 편집 화면으로 돌아옴 → "저장하지 못한 내용이 있습니다" → [불러오기] → [저장하기] 성공(403 없음)
4. 홈·`/documents`·`/admin`에서 1분 뒤 → "로그인이 끝났습니다 / 다시 로그인"(빈 목록 아님)
5. `docker compose restart backend` 뒤 같은 동작
