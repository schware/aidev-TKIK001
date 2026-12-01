# frontend (Next.js 화면 서버)

- 작성: 2026-12-01, AI Agent (claude_code), drafted_by: ai_agent
- 위치: `src/frontend/`
- 관련: TKIK001-D001, D007, 이슈 schware/aidev-TKIK001#1

## 하는 일

브라우저가 보는 유일한 주소다(ARC-08). 화면을 그리고, `/api/*` 요청은 Spring Boot(backend)로 넘긴다. 권한 판단은 하지 않고 API가 준 결과만 보여 준다. Markdown 렌더링·정제는 D5에서 여기에 넣는다(ARC-09).

지금(D1)은 첫 화면에서 `/api/system/ping`을 불러 연결 상태를 보여 주는 것뿐이다.

## 입력과 출력

| 경로 | 하는 일 |
|---|---|
| `/` | 첫 화면. 브라우저에서 `/api/system/ping`을 불러 "API 연결됨 — archive-api …"를 보여 준다 |
| `/api/*` | `next.config.ts`의 rewrites로 `http://backend:8080/api/*`에 넘긴다 |
| 그 밖 (`/actuator/*` 등) | 넘기지 않는다. Next.js에 없는 경로라 404 |

## 기술

- Next.js 16.4.6 (2026-12-01 기준 npm `latest`), React 19.3.0, TypeScript, App Router, `src/` 디렉터리 (D007)
- Node.js 24 (`node:24-slim` 이미지, D007)
- `output: "standalone"`으로 이미지에 필요한 파일만 담는다.
- UI 라이브러리와 CSS 프레임워크는 쓰지 않았다(D007 미해결 질문 2). create-next-app의 Tailwind 선택도 끄고 만들었다.
- `AGENTS.md`는 create-next-app이 만든 파일이다. `next dev`가 다시 만들므로 그대로 둔다.

## 구조

| 위치 | 내용 |
|---|---|
| `next.config.ts` | `/api/*` rewrites, standalone, `X-Powered-By` 끔 |
| `src/app/layout.tsx` | 공통 틀, `lang="ko"` |
| `src/app/page.tsx` | 첫 화면 |
| `src/app/api-status.tsx` | ping을 부르는 client component |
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
```

- 의존성을 처음 받을 때: 위 명령 대신 `sh -c 'npm ci'`.
- 브라우저로 볼 때: VS Code Remote의 포트 전달로 dell-debian의 `127.0.0.1:3000`을 연다.

## 설정

| 이름 | 위치 | 설명 |
|---|---|---|
| `BACKEND_URL` | 이미지 빌드 인자 (`docker-compose.yml`) | rewrites 대상. 기본 `http://backend:8080`. **빌드 때 정해지므로 바꾸면 이미지를 다시 빌드한다** |
| `FRONTEND_PORT` | `.env` | 호스트 포트. 기본 3000, `127.0.0.1`에만 열림 |
| `HOSTNAME`, `PORT` | Dockerfile | 컨테이너 안에서 `0.0.0.0:3000` |

비밀값은 없다.

## Log

- 표준 출력 → Docker json-file, 10MB × 3개(`docker-compose.yml`의 `x-logging`).
- 보기: `docker compose logs frontend`
- 시작: `▲ Next.js 16.4.6`, `✓ Ready`.
- 브라우저의 ping 실패는 화면과 브라우저 콘솔(`[api-status] ping failed: ...`)에 남는다.
- **부족한 점:** Next.js production 서버는 요청마다 log를 남기지 않는다. `/api/*` 요청은 backend의 요청 log에 남지만, 화면 요청(`/`)의 처리 결과는 남지 않는다(code-standards §1 "요청 처리 결과"). 화면이 생기는 D5에서 방법을 정한다.

## 자주 고칠 곳

| 이런 요구 | 볼 곳 |
|---|---|
| API 주소나 넘기는 경로를 바꾸고 싶다 | `next.config.ts`의 `rewrites`, `docker-compose.yml`의 `BACKEND_URL` |
| 첫 화면 내용 | `src/app/page.tsx` |
| 공통 틀·언어·제목 | `src/app/layout.tsx` |

## 의존하는 것

- backend (`docker-compose.yml`의 `backend`, healthy가 된 뒤 시작)
- 이미지: `node:24-slim`
- npm registry (빌드 시)
