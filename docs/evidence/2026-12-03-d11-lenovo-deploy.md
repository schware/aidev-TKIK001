# D11 lenovo-debian 운영 배포 (1차)

- 작성: 2026-12-03, AI Agent (claude_code), drafted_by: ai_agent
- 결정: TKIK001-D032 (배포 방식·운영 경로), D031 (nginx), D003·D004 (외부 접속·HTTP)
- 절차: `docs/deploy/lenovo-debian.md`
- 실행: Sun&Moon (lenovo-debian). 아래 사실은 Sun&Moon이 붙여 준 명령 결과와 말에서 옮겼다. **실제 도메인·포트·IP는 적지 않는다(D003).**
- 배포한 코드: GitHub `main` (`be28580` 이후, Sun&Moon이 clone한 시점의 commit — lenovo에서 `git log -1 --oneline`으로 확인해 여기에 적을 것: 미확인)

## 1. 결과 요약

**동작함 (Sun&Moon, 2026-12-03: "다 잘 되었어요").** 컨테이너 4개가 healthy이고, 집 안 PC에서 nginx 포트로 접속된다.

## 2. 확인한 것

| 확인 | 결과 | 출처 |
|---|---|---|
| 컨테이너 | `tkik001-mysql-1`, `tkik001-backend-1`, `tkik001-frontend-1`, `tkik001-nginx-1` 모두 `Up … (healthy)` | `docker compose ps -a` (Sun&Moon, 2026-12-03) |
| 내부 포트 | backend `127.0.0.1:8080`, frontend `127.0.0.1:3001`, mysql `127.0.0.1:3306` | 같은 출력 |
| T-31 직접 포트(일부) | 집 안 다른 PC에서 `<lenovo 내부 IP>:8080`, `:3001`에 연결되지 않음 (의도대로) | Sun&Moon의 curl 결과 |
| 허용 목록 | 공인 IP 2개 + 집 내부 대역 `/24` 하나 (값은 적지 않음) | Sun&Moon이 보여 준 `allow.conf` |
| 집 안 접속 | nginx 포트로 접속됨 | Sun&Moon |

## 3. 막혔던 것과 해결

| 증상 | 원인 | 해결 |
|---|---|---|
| 다른 PC에서 접속 안 됨 | `.env`를 `.env.example`에서 복사한 뒤 `PUBLIC_BIND=127.0.0.1`, `PUBLIC_PORT=3000`(개발 기본값)을 바꾸지 않아 nginx가 lenovo 자기 자신에게만 열림 | `.env`를 `PUBLIC_BIND=0.0.0.0`, `PUBLIC_PORT=<포트>`로 고치고 `docker compose up -d --wait nginx` |
| `https://…`로 시도 | 이 앱은 HTTP로 운영(D004) | `http://` |
| 8080·3001로 시도 | 이 포트는 `127.0.0.1`에만 열림(D031, 정상) | 화면은 nginx 포트(`PUBLIC_PORT`)로 |

Runbook에 이 두 가지(`.env`의 `PUBLIC_*`, 집 안 접속)를 보탰다.

## 4. 아직 확인하지 않은 것 (다음에 할 것)

Runbook 4절 표 기준. 결과가 나오면 이 문서에 더한다.

| # | 확인 | 상태 |
|---|---|---|
| 2 | **nginx 로그 맨 앞 IP가 실제 접속 IP인가** (`172.x.0.1`이면 허용 목록이 무의미, D031 가정) | 미확인 |
| 3 | 허용하지 않은 곳(휴대폰 데이터망)에서 403 | 미확인 |
| 4 | `ss -ltn`: `<포트>`만 `0.0.0.0` | 미확인 (ps 출력으로 간접 확인) |
| 5·6 | 소유자 로그인 / 다른 GitHub 계정 거부 | 미확인 |
| 7·8 | 공개 문서 비로그인 열기 / 비공개 404 | 미확인 |
| 9 | `contents/.git` 저장마다 commit | 미확인 |
| 10 | 재부팅 뒤 자동 기동 | 미확인 (Sun&Moon이 재기동 예정, 2026-12-03) |
| - | 밖(집 밖)에서 도메인으로 접속, 공유기 포트 포워딩 | 미확인 |
| - | 운영 중인 commit (`git log -1 --oneline`) | 미확인 |

## 5. localhost를 바라보는 곳 — 원인 확인됨 (Sun&Moon 제보, 2026-12-03)

- 제보: "숨어 있는 버그가 있네요. LOCALHOST를 바라보는 구간이 많네요." Sun&Moon이 본 곳을 다시 정리해 공유하기로 함(대기).
- AI Agent 확인(2026-12-03, `main`): 코드에 박힌 `localhost`는 없다. 포트 `127.0.0.1` 바인딩(의도), healthcheck, DB 기본값(compose가 덮어씀), git 작성자 이름표뿐이다.
- 의심 1순위(가정): lenovo `.env`의 `APP_BASE_URL`이 예시 값 `http://localhost:3000` 그대로. 그러면 GitHub 로그인 뒤 `localhost`로 돌아가 다른 PC에서 로그인이 안 된다. 확인: `grep -E '^(APP_BASE_URL|PUBLIC_BIND|PUBLIC_PORT|ARCHIVE_DATA_DIR)=' .env`
- 근본 문제 후보: 예시 파일(`.env.example`)의 개발용 값이 운영에 조용히 쓰이는 구조. 개선안(제안, 미결정): 운영용 예시 파일을 따로 두고 값을 비워 두어, 바꾸지 않으면 기동이 멈추게 한다.
- **원인 확인 (Sun&Moon, 2026-12-03):** lenovo `.env`가 `APP_BASE_URL=http://localhost:3000`. 증상은 "운영에서 로그인하면 localhost로 감". 해결은 Runbook 4.2 표. 고친 뒤 로그인 결과: 미확인.
