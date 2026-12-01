# Next.js 경유 Spring Boot API 호출 확인 (T-35 기본)

- 확인: 2026-12-01, AI Agent (claude_code), drafted_by: ai_agent
- 환경: dell-debian, Docker 29.9.2 / Compose v5.6.1, Next.js 16.4.6 (`node:24-slim`), Spring Boot 4.2.0, MySQL 8.4.13
- 관련: ARC-08, T-35(기본), TKIK001-D007, 이슈 schware/aidev-TKIK001#1
- 완료 조건 중 "Next.js를 거쳐 Spring Boot API 호출이 성공한다"에 해당한다.
- T-35 전체(세션 쿠키, CSRF 헤더, 신뢰하지 않는 `Forwarded` 헤더 무시)는 D2·D10에서 확인한다. 여기서는 전달만 확인했다.

## 실행한 명령

```bash
# lint와 타입 검사 (컨테이너 안)
docker run --rm -u "$(id -u):$(id -g)" -e HOME=/tmp -v "$PWD/src/frontend:/work" -w /work node:24-slim \
  sh -c 'npx eslint . && npx tsc --noEmit'      # 통과

docker compose build frontend                    # Compiled successfully, / 와 /_not-found 정적 생성
docker compose up -d --wait                      # mysql, backend, frontend 모두 Healthy
curl -s -D - http://127.0.0.1:3000/api/system/ping
curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:3000/actuator/health
curl -s http://127.0.0.1:3000/
```

## 결과

| 항목 | 결과 |
|---|---|
| `GET http://127.0.0.1:3000/api/system/ping` (Next.js) | HTTP 200, `application/json`, `{"status":"ok","service":"archive-api","version":"0.0.1-SNAPSHOT","schemaVersion":"1",...}` |
| 같은 요청이 Spring Boot에 도착 | backend log `method=GET path=/api/system/ping status=200` (같은 시각) |
| `/api` 밖 경로는 넘기지 않음 | `GET :3000/actuator/health` → HTTP 404 |
| 첫 화면 | HTTP 200, `<title>AI Thinking Archive</title>` |
| 컨테이너 상태 | 셋 다 `Up (healthy)` |
| frontend 실행 사용자 | `uid=1000(node)` (root 아님) |
| 포트 바인딩 | `127.0.0.1:3000`, `127.0.0.1:8080`, `127.0.0.1:3306` |

## 확인하지 않은 것

- 브라우저에서 첫 화면의 "API 연결됨" 문구가 나오는지는 실제 브라우저로 보지 않았다(curl은 JavaScript를 실행하지 않는다). Sun&Moon이 VS Code 포트 전달로 `127.0.0.1:3000`을 열어 확인한다.
- Next.js가 Spring Boot로 넘길 때 붙이는 `X-Forwarded-*` 헤더의 내용은 확인하지 않았다. Spring Boot는 `forward-headers-strategy: none`으로 이 헤더를 쓰지 않는다. D10(T-35)에서 확인한다.

## 실패와 조치

없음.
