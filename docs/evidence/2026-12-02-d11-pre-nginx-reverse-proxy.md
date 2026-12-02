# D11 전: nginx 리버스 프록시 (이슈 #23)

- 작성: 2026-12-02, AI Agent (claude_code), drafted_by: ai_agent
- 결정: TKIK001-D031 (D003 미해결 질문 1~3, D030 조정)
- 관련 검토: 독립 AI 검토 #21 W-1, S-6
- 환경: dell-debian 개발 서버, Docker Compose, `nginx:1.30-alpine`(1.30.8), 기준 `main` `8f67e65` + 작업 트리 변경

## 1. 바꾼 것

| 곳 | 내용 |
|---|---|
| `docker-compose.yml` | `nginx` 서비스 추가(`${PUBLIC_BIND:-127.0.0.1}:${PUBLIC_PORT:-3000}`). `frontend`의 호스트 포트는 `127.0.0.1:${NEXT_PORT:-3001}`로 이동 |
| `docker/nginx/nginx.conf` | `allow.conf` include + `deny all`, 로그인 경로 `limit_req`(20r/m, burst 5), 전달 헤더 덮어쓰기, `client_max_body_size 2m`, `server_tokens off`, `proxy_buffering off`, 쿼리 문자열 없는 접근 로그 |
| `docker/nginx/allow.conf.example` | 허용 목록 예시(문서용 주소만) |
| `RequestPaths` (신규), `LoginRateLimitFilter`, `RequestSizeLimitFilter` | 원문 URI 대신 `servletPath + pathInfo`로 경로 비교 (W-1) |
| 테스트 | `LoginRateLimitFilterTest.t08_encodedLoginPathDoesNotBypass`, `RequestSizeLimitFilterTest`(신규 3개) |
| 문서 | Master §4·ARC-08·SEC-01·SEC-02·OPS-01·C-37, Tech §7·T-08·T-31·T-35, Impl-Ops §1·D11·§6·§7 Runbook, design 3개, `current-state.md`, `plan.md`, D003·D030 덧붙임 |

## 2. 수정 전 재현 (#21 W-1) — 2026-12-02

Next.js(당시 `127.0.0.1:3000`) 경유, 바꾸기 전 backend 이미지:

```text
$ curl -s -o /dev/null -w '%{http_code} ' "http://127.0.0.1:3000/api/%61uth/oauth2/authorization/github"   (3번)
302 302 302
$ curl -sI ... | grep -i location
location: https://github.com/login/oauth/authorize?response_type=code&client_id=<숨김>&...&redirect_uri=http://localhost:3000/api/auth/login/oauth2/code/github...
```

- Next.js는 `%61`을 디코딩하지 않고 그대로 넘긴다. Spring Security는 그 요청을 로그인 시작으로 처리하고, rate limit 필터는 세지 않았다. **#21의 가정은 사실이었다.**

## 3. 결과

| 테스트 | 방법 | 결과 |
|---|---|---|
| T-08 nginx (IP별, 인코딩 경로) | nginx `127.0.0.1:3000`으로 `/api/%61uth/oauth2/authorization/github` 35번 | `302` × 6, 그 뒤 `429` × 29 (burst 5 + 1). **통과** |
| T-08 앱 (전체 기준, 실제 Tomcat) | 새 backend 이미지 `127.0.0.1:8080`에 `/api/%61uth/...`와 `/api/auth/%6Cogin/...`를 번갈아 35번 | `302` × 30, 그 뒤 `429` × 5. **통과** |
| T-31 미등록 IP | 허용 목록이 빈 상태에서 `curl 127.0.0.1:3000/` | `403`, nginx log `access forbidden by rule, client: 172.21.0.1` |
| T-31 미등록 IP (허용 뒤) | 같은 Docker 망의 다른 컨테이너(`curlimages/curl`)에서 `http://nginx:8080/` | `403` |
| T-31 직접 포트 | `docker compose ps` | Next.js `127.0.0.1:3001`, Spring Boot `127.0.0.1:8080`, MySQL `127.0.0.1:3306`, nginx `127.0.0.1:3000`(개발) |
| T-35 전달 헤더 | 같은 `nginx.conf` 앞에 헤더를 그대로 돌려주는 임시 서버를 두고, `X-Forwarded-For: 6.6.6.6`, `X-Real-IP`, `X-Forwarded-Host: evil.example`, `X-Forwarded-Port`, `X-Forwarded-Proto: https`, `Forwarded`를 위조해 요청 | 뒤로 넘어간 값: `X-Forwarded-For`·`X-Real-IP` = 실제 접속 IP, `X-Forwarded-Proto: http`. 위조한 `X-Forwarded-Host`·`X-Forwarded-Port`·`Forwarded`는 없음. **통과** |
| T-35 OAuth 주소 | 위 2절의 Location | `redirect_uri`가 `APP_BASE_URL` 그대로(전달 헤더 영향 없음, `ForwardedHeadersTest`도 통과) |
| #21 S-6 proxy 404 | `curl -sI http://127.0.0.1:3000/p/00000000` (nginx 경유) | `404`, `Content-Security-Policy`·`nosniff`·`Referrer-Policy` 있음, `Server: nginx`(버전 없음). **통과** |
| #21 S-6 proxy 301 | — | **확인 못 함.** 개발 DB에 공개 문서가 없다. 브라우저 확인 때 공개 문서를 하나 만들고 제목을 바꾼 뒤 옛 주소로 `curl -sI`를 본다 |
| 설정 검사·다시 읽기 | `docker compose exec nginx nginx -t` → `nginx -s reload` | `test is successful`, 이후 허용 IP 200 |
| securityTest | `src/backend/scripts/gradle.sh --with-docker securityTest` | 124개 통과(실패 0) |
| Spring Boot 전체 | `src/backend/scripts/gradle.sh --with-docker test` | 210개 통과(실패 0) |

- 확인은 scratchpad의 임시 허용 목록으로 했다(`compose` override). 실제 `/srv/data/aidev-tkik001/config/nginx/allow.conf`는 root 소유 폴더라 Sun&Moon이 만든다.

## 4. Spring Boot 전체 테스트

`src/backend/scripts/gradle.sh --with-docker test`: 210개, 실패 0, 오류 0, 건너뜀 0 (2026-12-02, 3분 4초). 기존 206개에서 W-1 사례 4개가 늘었다. `DocumentApiTest.requestBodyOverTwoMibGets413`(MockMvc)도 바뀐 경로 비교로 통과.

## 5. 남은 것·가정

- **가정:** 운영(lenovo-debian)에서는 외부 접속이 iptables DNAT로 들어와 nginx가 실제 접속 IP를 본다. 개발 서버의 `127.0.0.1` 접속은 `docker-proxy`를 거쳐 gateway 주소(`172.21.0.1`)로 보였다. D11에서 접근 로그로 확인하고, gateway 주소로 보이면 배포를 멈춘다(Impl-Ops D11).
- **가정:** `burst=5`는 로그인 한 번(시작 1 + callback 1)과 몇 번의 재시도에 충분하다. 브라우저 확인 때 실제 로그인으로 본다.
- `proxy_buffering off`로 Suspense 화면이 나눠 오는지는 브라우저에서 보지 않았다(Next.js 문서 기준).
- S-6의 301 확인(위 표).
