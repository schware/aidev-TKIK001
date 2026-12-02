# 독립 AI 검토 안내서 (D031 nginx 리버스 프록시)

- 작성: 2026-12-02, AI Agent (claude_code), drafted_by: ai_agent
- 근거: TKIK001-D031(`risk_level: high`), TKIK001-D030 결론 3, 00.common §12.3, 이슈 schware/aidev-TKIK001#23
- 대상: PR #24 (`feat/23-nginx-reverse-proxy`, commit `dd37f94`)와 `main` `8f67e65`의 차이. 차이를 보는 명령: `git diff 8f67e65 dd37f94`
- 이전 검토: #21 (`main` `73fe9c3` 전체). 그때 No Issue였던 부분은 다시 보지 않아도 된다. 단, 이번 변경이 그 판단을 바꾸는지는 본다.

## 이 문서를 받은 검토자(새 AI 세션)에게

- 이 변경을 만든 세션과 **다른 세션**이어야 한다(§12.3). 이 문서는 볼 곳을 줄여 주는 안내일 뿐이고 결론을 정해 주지 않는다. 여기 적힌 설명도 틀렸을 수 있다고 보고 코드와 설정을 직접 확인한다.
- 먼저 읽는다: `CLAUDE.md`, `current-state.md`, `records/07.decision/TKIK001-D031.md`, `docs/design/dev-environment.md`의 "nginx" 절, Tech §7(`docs/reference/ai-thinking-archive-v0.9.1-metrics-tech.md`).
- 코드·설정·결정 기록·`status`는 고치지 않는다. 찾은 것만 보고한다.
- 결과는 항목마다 **Blocking / Warning / Suggestion / No Issue** 중 하나로 적고, 근거(파일:줄)와 재현 방법을 붙인다. 결과는 PR #24나 #23에 올리고, 사람이 `docs/evidence/YYYY-MM-DD-d031-independent-review.md`로 옮긴다.
- 테스트를 돌릴 수 없는 환경(Windows 문서 PC 등)이면, 재현은 "Linux(dell-debian)에서" 실행할 명령으로 적는다.

## 무엇이 바뀌었나 (요약)

```text
Browser ── 외부 전용 포트 ── nginx (allow/deny, login limit_req, 전달 헤더 덮어쓰기)
                              └─ Next.js (127.0.0.1:3001) ── /api/* ── Spring Boot (127.0.0.1:8080)
```

- 외부 포트는 nginx 하나만 연다. 허용 목록은 저장소 밖 파일(`config/nginx/allow.conf`)을 `include`하고, 그 뒤에 `deny all`이 온다.
- 로그인 시작·callback에 nginx IP별 `limit_req`(20r/m, burst 5)가 걸린다. 앱 필터(전체 1분 30번)도 그대로 있다.
- 앱 필터가 경로를 원문 URI가 아니라 `servletPath + pathInfo`로 비교한다(#21 W-1 수정).
- 앱은 전달 헤더를 계속 믿지 않는다. 보안 헤더는 Next.js에 남았다.

## 반드시 볼 것 (우선순위 순)

### 1. IP 허용 목록 — 모두 막히거나, 모두 열리는 경우가 있는가

- 파일: `docker/nginx/nginx.conf`(server 블록의 `include` + `deny all`), `docker-compose.yml`(nginx `volumes`, `ports`), `docker/nginx/allow.conf.example`
- 질문:
  - 허용 파일이 없거나 비었거나 문법이 틀리거나 폴더 bind mount의 원본이 없을 때, nginx가 "기동 실패(모두 막힘)"로 끝나는가? 실수로 모두 열리는 경우는 없는가? 작성 세션은 "파일이 없으면 기동하지 않는다"고 적었지만 **직접 시험하지 않았다.**
  - 허용 파일 안에 `allow all;`이나 `deny`를 우회하는 다른 지시어(`satisfy`, 새 `location`, 다른 `include`)를 넣을 수 있다. 그 파일을 쓸 수 있는 사람(root)만 가능하다는 전제가 맞는가?
  - `ports`의 `PUBLIC_BIND` 기본값이 `127.0.0.1`인가? 운영에서 `0.0.0.0`으로 열었을 때 Next.js(3001)·Spring Boot(8080)·MySQL(3306)이 함께 열리는 경로가 있는가?
  - healthcheck용 `127.0.0.1:8081` server 블록에 컨테이너 밖에서 닿을 수 있는가?
- 알려진 가정(아래 "알려진 사항" 1): 운영에서 nginx가 실제 접속 IP를 보는지.

### 2. 로그인 rate limit — 피할 수 있는가

- 파일: `docker/nginx/nginx.conf`(`limit_req_zone`, `location ^~ /api/auth/oauth2/authorization/`, `location ^~ /api/auth/login/`), `common/web/RequestPaths.java`, `auth/LoginRateLimitFilter.java`, `common/web/RequestSizeLimitFilter.java`, 테스트 `LoginRateLimitFilterTest`, `RequestSizeLimitFilterTest`
- 질문:
  - nginx `location`을 피하면서 Spring Security에는 로그인 시작·callback으로 처리되는 경로가 있는가? 예) `//api/auth/...`, `/api/auth//oauth2/...`, `/api/./auth/...`, `;` 경로 파라미터, 대소문자, 끝의 `/`, `%2F`, 이중 인코딩(`%2561`)
  - `servletPath + pathInfo`가 Tomcat(Spring Boot 4.2 내장)에서 정말 디코딩·정규화된 값인가? `getRequestURI()`보다 나쁜 경우(빈 값, `null`, 다른 서블릿 매핑)는 없는가? 단위 테스트는 `MockHttpServletRequest`에 `servletPath`를 직접 넣는다. 그래서 Tomcat 동작은 증거의 curl 결과(31번째부터 429)로만 확인됐다.
  - `burst=5 nodelay`와 `rate=20r/m`이 결정(D031 결론 4, "IP당 1분 20번")과 맞는가? 정상 로그인(시작 1 + callback 1)이 막힐 가능성은?
  - `zone=login:1m`이 차면 어떻게 동작하는가? 개인 규모·허용 IP 전제에서 문제인가?

### 3. 전달 헤더와 Host — 뒤쪽이 속을 수 있는가

- 파일: `docker/nginx/nginx.conf`(`proxy_set_header` 줄), `src/frontend/src/proxy.ts`(301에 `request.url` 사용), `src/frontend/next.config.ts`(rewrites), Spring `application.yml`(`forward-headers-strategy: none`, `APP_BASE_URL`)
- 질문:
  - nginx가 지우지 않는 헤더 중에 Next.js 16.4.6이나 Spring Boot가 믿는 것이 있는가? 예) `X-Forwarded-Prefix`, `X-Forwarded-Server`, `x-middleware-subrequest`(Next.js proxy/middleware 우회에 쓰인 적 있는 내부 헤더), `x-invoke-*`, `x-nextjs-*`
  - `proxy_set_header Host $http_host`가 클라이언트의 Host를 그대로 넘긴다(nginx 앞 구조와 같은 동작). `proxy.ts`의 301 `Location`이나 다른 절대 주소가 Host로 바뀌어 다른 사람에게 영향을 줄 수 있는가? 캐시는 없다(#21 A-8).
  - `server_name _`(default_server) 하나만 있다. Host를 실제 도메인으로 고정해야 하는가? 도메인은 저장소에 적지 않는다는 제약(D003)이 있다.

### 4. 로그·헤더·기타 nginx 설정

- 접근 로그 `log_format archive`: `$uri`(쿼리 문자열 없음)만 남긴다. 비공개 문서 제목·본문, 검색어(D025), 세션 쿠키가 로그에 남는 길이 있는가? 오류 로그(`error_log warn`)의 `request:` 줄은 쿼리 문자열을 포함하는가?
- `client_max_body_size 2m`과 앱 상한(2 MiB)의 관계, 타임아웃 값, `proxy_buffering off`(Next.js streaming)에 부작용이 있는가?
- nginx가 직접 만드는 403·429·502 응답에는 CSP가 없다(D031 결론 6은 Next.js에만 둔다). 이 선택에 위험이 있는가?
- 이미지 `nginx:1.30-alpine`(stable, 1.30.8 확인)의 master 프로세스는 root로 돈다. 개인 규모에서 받아들일 만한가?

### 5. 결정·명세·문서 정합성

- TKIK001-D031 결론과 실제 설정·코드가 같은가? (`current-state.md`, Tech §7, Master SEC-01·02·ARC-08·OPS-01, Impl-Ops §6 체크리스트·§7 Runbook "IP 허용 목록 갱신·nginx 다시 읽기")
- D003 "답" 절, D030 "리버스 프록시 뒤 조정" 절이 결정 본문을 바꾸지 않고 덧붙이기만 했는가?
- Runbook대로 하면 IP를 바꿀 수 있는가? 놓친 단계(권한, 파일 위치, 확인 방법)는?

## 알려진 사항 (새로 보고하지 않아도 됨)

1. **가정:** 운영(lenovo-debian)에서는 외부 접속이 iptables DNAT로 들어와 nginx가 실제 접속 IP를 본다. 개발 서버의 `127.0.0.1` 접속은 `docker-proxy`를 거쳐 gateway 주소(`172.21.0.1`)로 보였다. D11에서 확인하고, gateway 주소로 보이면 배포를 멈추기로 Impl-Ops D11에 적었다. 이 확인 방법이 충분한지는 의견을 줘도 된다.
2. #21 S-6의 301 응답에 CSP가 붙는지는 공개 문서가 없어 확인하지 못했다(404는 확인).
3. 실제 브라우저 확인(로그인 burst, streaming 화면)은 아직 사람이 하지 않았다.
4. 실제 허용 목록 파일은 아직 없다. 개발 확인은 scratchpad의 임시 목록(compose override)으로 했다.
5. #21의 W-2, S-1~S-5 중 이번 PR에 넣지 않은 것은 그대로 남아 있다.

## 확인에 쓸 명령 (Linux, dell-debian)

```bash
git diff 8f67e65 dd37f94 --stat
src/backend/scripts/gradle.sh --with-docker securityTest
docker compose up -d --wait && docker compose ps

# nginx 설정 검사, 허용 목록 다시 읽기
docker compose exec nginx nginx -t
docker compose exec nginx nginx -s reload

# 로그인 제한 (nginx 경유, 7번째부터 429가 기대값)
for i in $(seq 1 35); do curl -s -o /dev/null -w '%{http_code} ' "http://127.0.0.1:3000/api/%61uth/oauth2/authorization/github"; done; echo

# 앱 필터만 (backend 직접, 31번째부터 429가 기대값)
for i in $(seq 1 35); do curl -s -o /dev/null -w '%{http_code} ' "http://127.0.0.1:8080/api/%61uth/oauth2/authorization/github"; done; echo

# 허용 안 된 IP (같은 Docker 망의 다른 컨테이너, 403이 기대값)
docker run --rm --network tkik001_default curlimages/curl:latest -s -o /dev/null -w '%{http_code}\n' http://nginx:8080/
```

- 두 rate limit은 1분 창이다. 다음 확인 전에 1분 기다린다.
- 전달 헤더(T-35) 확인 방법은 증거 `docs/evidence/2026-12-02-d11-pre-nginx-reverse-proxy.md` 3절에 있다(헤더를 그대로 돌려주는 임시 서버를 nginx 뒤에 둔다).
