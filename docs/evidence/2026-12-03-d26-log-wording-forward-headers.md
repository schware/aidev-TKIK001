# D031 독립 검토 반영: 로그 문구 정정(W-1), nginx 전달 헤더 비우기(S-2) (이슈 #26)

- 작성: 2026-12-03, AI Agent (claude_code), drafted_by: ai_agent
- 기준: `main` `eae37f7` + 작업 트리 변경
- 결정: TKIK001-D025, TKIK001-D031 (결론은 그대로, 정정 절로 표현 보완, 07.decision §7.3)
- 근거: PR #24 독립 AI 검토 W-1, S-2. Sun&Moon 결정 2026-12-02
- 범위 추가 (Sun&Moon 2026-12-03): `nginx.conf` 주석 두 곳, Impl-Ops 배포 체크리스트, D031 결론 5의 `Host` 문장

## 1. 바꾼 것

| 곳 | 내용 |
|---|---|
| `docker/nginx/nginx.conf` | `proxy_set_header` 5줄 추가(`X-Forwarded-Prefix`, `X-Forwarded-Server`, `X-Forwarded-Ssl`, `X-Original-URL`, `x-middleware-subrequest`를 비움). 로그·전달 헤더 주석을 실제 동작대로 |
| `TKIK001-D025` | 결론 5 옆 "정정: 본문 끝 정정 절 참조", 정정 절(오류 로그에 검색어, Sun&Moon 수용) |
| `TKIK001-D031` | 결론 5·7 옆 같은 표시, 정정 절 두 항목(로그, 전달 헤더와 `Host`) |
| `current-state.md` | 검색어 log 문장, 전달 헤더 문장 |
| `docs/design/dev-environment.md` | nginx 절의 로그·전달 헤더 |
| `docs/design/backend.md` | `forward-headers-strategy` 설명 |
| Tech §7, T-35 | 로그 문장, 전달 헤더 문장 |
| Impl-Ops §6 | 배포 체크리스트의 전달 헤더 항목 |

## 2. 확인: echo 서버 (증거 `2026-12-02-d11-pre-nginx-reverse-proxy.md` 3절과 같은 방법) — 2026-12-03

같은 `nginx.conf` 뒤에 받은 헤더를 모두 돌려주는 임시 서버(`python:3-alpine`)를 두고, 같은 Docker 망의 다른 컨테이너에서 보냈다. 허용 목록은 임시 `allow all;`.

```text
$ curl -s -H "X-Forwarded-For: 6.6.6.6" -H "X-Real-IP: 6.6.6.6" -H "X-Forwarded-Proto: https" \
    -H "X-Forwarded-Host: evil.example" -H "X-Forwarded-Port: 1" -H "Forwarded: for=6.6.6.6" \
    -H "X-Forwarded-Prefix: /evil" -H "X-Forwarded-Server: evil" -H "X-Forwarded-Ssl: on" \
    -H "X-Original-URL: /admin" -H "x-middleware-subrequest: middleware" http://t35nginx:8080/
```

뒤쪽이 받은 헤더(전부):

```text
Host: t35nginx:8080
X-Forwarded-For: 172.22.0.4
X-Real-IP: 172.22.0.4
X-Forwarded-Proto: http
User-Agent: curl/8.23.0
Accept: */*
```

| 확인 | 결과 |
|---|---|
| 위험한 전달 헤더 8개(`X-Forwarded-Host`, `X-Forwarded-Port`, `Forwarded`, `X-Forwarded-Prefix`, `X-Forwarded-Server`, `X-Forwarded-Ssl`, `X-Original-URL`, `x-middleware-subrequest`) | 하나도 넘어가지 않음. **통과** |
| `X-Forwarded-For`, `X-Real-IP` | 클라이언트 값 `6.6.6.6`이 아니라 접속 IP `172.22.0.4`. **통과** |
| `X-Forwarded-Proto` | 클라이언트 값 `https`가 아니라 `http`(`$scheme`). **통과** |
| `Host` | 클라이언트 값 그대로(설정 `$http_host`). D031 정정 절과 같음 |
| 실행 중인 nginx | `nginx -t` 성공 → `nginx -s reload` → `localhost:3000` 200 |

## 3. 문구 다시 검색 (2026-12-03)

"검색어를 남기지 않는다", "쿼리 문자열(검색어)은 남기지 않는다", "전달 헤더를 버린다", "X-Forwarded-*를 버린다", "nginx가 정한 값만", "덮어쓰" 류를 저장소(코드·설정·문서·결정)에서 다시 찾았다. 남은 곳:

| 곳 | 판단 |
|---|---|
| D025 결론 5, D031 결론 5·7 | 결론 문장은 바꾸지 않는 방식이라 그대로 두고 "정정: 본문 끝 정정 절 참조"를 붙였다 |
| D025·D031 정정 절 | 틀린 문장을 인용한 것 |
| Master C-37 "전달 헤더 덮어쓰기" | 변경 내역(그때의 기록). 이번 정정은 C-38로 더했다 |
| `docs/evidence/2026-12-02-*`, `docs/reviews/` | 그 시점의 기록이라 고치지 않는다 |
| `docs/design/backend.md` 229행 "검색어와 Tag 값은 log에 남기지 않는다" | 앱 로그 이야기라 사실과 맞다 |

현재 규칙·설계·명세 문서에는 사실보다 강한 문구가 남지 않았다.
