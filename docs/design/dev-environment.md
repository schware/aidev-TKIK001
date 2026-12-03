# 개발 환경 (dell-debian)

- 작성: 2026-12-01, AI Agent (claude_code), drafted_by: ai_agent
- 관련: TKIK001-D002, D009, D010, D011, D012, D018, 이슈 schware/aidev-TKIK001#1, #7
- 갱신: 2026-12-02 문서 데이터 폴더 (D018, 이슈 #7)
- 갱신: 2026-12-02 nginx 리버스 프록시 (TKIK001-D031, 이슈 #23)
- 갱신: 2026-12-03 log 파일 (TKIK001-D034, 이슈 #37)

## 하는 일

dell-debian에서 개발용 컨테이너(MySQL 8.4, Spring Boot, Next.js, nginx, log 정리)를 Docker Compose 파일 하나로 띄운다.

## 구성

| 서비스 | 이미지 | 열린 포트 | 데이터 |
|---|---|---|---|
| `mysql` | `mysql:8.4` | `127.0.0.1:${MYSQL_PORT}` (기본 3306) | named volume `tkik001_mysql-data` (D011) |
| `backend` | `tkik001/archive-api:dev` (`src/backend/Dockerfile`) | `127.0.0.1:${BACKEND_PORT}` (기본 8080) | bind mount `${ARCHIVE_DATA_DIR}/contents` → `/data/contents` (D018). 설명: `docs/design/backend.md` |
| `frontend` | `tkik001/frontend:dev` (`src/frontend/Dockerfile`) | `127.0.0.1:${NEXT_PORT}` (기본 3001, 서버 안 직접 확인용) | 없음. 설명: `docs/design/frontend.md` |
| `nginx` | `nginx:1.30-alpine` | `${PUBLIC_BIND}:${PUBLIC_PORT}` (기본 `127.0.0.1:3000`). **브라우저가 보는 유일한 주소** | bind mount `docker/nginx/nginx.conf`, `${ARCHIVE_DATA_DIR}/config/nginx` → `/etc/nginx/allow` (읽기 전용) |

시작 순서: `mysql`(healthy) → `backend`(healthy) → `frontend`(healthy) → `nginx`. `docker compose up -d --wait`로 모두 healthy가 될 때까지 기다린다.

- 문서 데이터 폴더 (D018): 서버 `/srv/data/aidev-tkik001/contents`(`.env`의 `ARCHIVE_DATA_DIR`, 기본값 같음). 코드 저장소 밖이다. 처음 한 번 만든다.

  ```bash
  sudo mkdir -p /srv/data/aidev-tkik001/contents/{private,public,.archive}
  sudo chown -R 10001:10001 /srv/data/aidev-tkik001/contents
  ```

  소유자가 컨테이너 사용자(uid 10001)라서 서버 계정은 읽기만 한다. 폴더가 없으면 backend가 시작하지 않는다(`contents root does not exist`). 개발 DB와 달리 지우면 안 되는 원본이다.
- Docker는 root 데몬이다(D010). 포트는 `127.0.0.1`에만 연다(D009, SEC-01). 운영에서 외부에 여는 것은 nginx 하나다(TKIK001-D031).
- MySQL 설정: `utf8mb4` / `utf8mb4_unicode_ci`, 서버 시간대 UTC(DOC-07).
- 계정 두 개 (Tech §2.5):
  - `MYSQL_MIGRATION_USER`: Flyway가 쓴다. `archive` DB의 모든 권한.
  - `MYSQL_APP_USER`: 애플리케이션이 쓴다. `SELECT, INSERT, UPDATE, DELETE`만. `docker/mysql/initdb/01-app-user.sh`가 빈 볼륨으로 처음 시작할 때 만든다.

## Java 빌드

Java는 서버에 설치하지 않는다. Gradle 빌드·테스트는 컨테이너 안에서 한다(Sun&Moon, 2026-12-01 이 프로젝트 채팅). 명령은 `docs/design/backend.md`에 있다.

## 설정

| 이름 | 위치 | 설명 |
|---|---|---|
| `MYSQL_PORT`, `MYSQL_DATABASE` | `.env` | 포트, DB 이름 |
| `MYSQL_ROOT_PASSWORD` | `.env` | root 비밀번호 |
| `MYSQL_MIGRATION_USER`, `MYSQL_MIGRATION_PASSWORD` | `.env` | Flyway 계정 |
| `MYSQL_APP_USER`, `MYSQL_APP_PASSWORD` | `.env` | 앱 계정 |
| `BACKEND_PORT`, `NEXT_PORT` | `.env` | 호스트 포트 (`127.0.0.1`, 직접 확인용). 예전 `FRONTEND_PORT`는 쓰지 않는다 |
| `PUBLIC_BIND`, `PUBLIC_PORT` | `.env` | nginx가 여는 주소·포트. 개발 `127.0.0.1`·`3000`, 운영 `0.0.0.0`·전용 포트 |
| IP 허용 목록 | `${ARCHIVE_DATA_DIR}/config/nginx/allow.conf` (저장소 밖) | `allow <IP>;` 줄. 예시 `docker/nginx/allow.conf.example` |
| `APP_BASE_URL`, `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET`, `BOOTSTRAP_ADMIN_GITHUB_ID`, `SESSION_COOKIE_SECURE` | `.env` | GitHub 로그인. 설명은 `docs/design/backend.md` |

- `.env`는 저장소 루트에 두고 Git에 넣지 않는다(`.gitignore`). 형식은 `.env.example`을 본다. 파일 권한은 `600`.
- 처음 준비: `.env.example`을 `.env`로 복사하고 `<change-me>`를 임의 값으로 바꾼다.

## 실행 방법

```bash
docker compose up -d --wait     # 시작하고 healthy가 될 때까지 기다림
docker compose ps               # 상태
docker compose stop             # 멈춤 (데이터 유지)
docker compose down             # 컨테이너 삭제 (데이터 유지)
```

개발 DB 초기화 (데이터가 모두 지워진다. 합성 데이터만 있으므로 허용, D011):

```bash
docker compose down -v          # 볼륨까지 삭제
docker compose up -d --wait     # 빈 DB로 다시 시작, initdb 스크립트 다시 실행
```

DB 접속 (컨테이너 안에서):

```bash
docker compose exec mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" archive'
```

## nginx (TKIK001-D031)

브라우저 → nginx(IP 허용, 로그인 경로 IP별 제한, 전달 헤더 정리) → Next.js → `/api/*` → Spring Boot.

- 설정: `docker/nginx/nginx.conf`. 무엇을 왜 하는지는 파일 주석과 Tech §7에 있다.
- **IP 허용 목록:** `deny all`이 기본이고 `allow.conf`만 연다. 파일이 없으면 nginx가 기동하지 않는다(모두 막힘). 처음 한 번 만든다.

  ```bash
  sudo mkdir -p /srv/data/aidev-tkik001/config/nginx
  sudo cp docker/nginx/allow.conf.example /srv/data/aidev-tkik001/config/nginx/allow.conf
  sudo editor /srv/data/aidev-tkik001/config/nginx/allow.conf
  ```

- **개발 서버에서 넣을 주소:** 서버 안(VS Code 포트 전달 포함)에서 `127.0.0.1:3000`으로 들어오면 nginx에는 Docker 망의 gateway 주소로 보인다(dell-debian에서 `172.21.0.1`, 2026-12-02 확인). Docker가 loopback 접속을 `docker-proxy`로 넘기기 때문이다. 값은 `docker compose logs nginx`의 403 줄(`client: ...`)에서 확인한다. 개발 망을 다시 만들면 바뀔 수 있다.
- **운영(lenovo-debian):** 외부 접속은 iptables DNAT로 들어와 실제 접속 IP가 보인다고 가정한다(확인 안 함). D11에서 접근 로그로 확인한다. gateway 주소로 보이면 허용 목록이 의미가 없으므로 배포를 멈춘다.
- **IP가 바뀌면:** Impl-Ops §7 "IP 허용 목록 갱신·nginx 다시 읽기" (`nginx -t` → `nginx -s reload`).
- **로그인 제한:** `/api/auth/oauth2/authorization/`, `/api/auth/login/`에 IP당 1분 20번(`burst=5`, 한꺼번에 6번), 넘으면 429. 앱에도 전체 기준 1분 30번 제한이 따로 있다(`docs/design/backend.md`).
- **로그:** 접근 로그는 `IP [시각] "메서드 경로" 상태 크기 시간`. 앱 로그와 nginx 접근 로그에는 쿼리 문자열(검색어)을 남기지 않는다. nginx 오류 로그에는 오류가 난 요청의 요청 줄(쿼리 포함)이 남는다(rate limit 초과, 502·504 등).
- **전달 헤더:** nginx는 앱이 쓰는 전달 헤더(`X-Forwarded-For`, `X-Forwarded-Proto`, `X-Real-IP`)를 접속 정보로 다시 쓰고, 위험한 전달 헤더(`X-Forwarded-Host`, `X-Forwarded-Port`, `Forwarded`, `X-Forwarded-Prefix`, `X-Forwarded-Server`, `X-Forwarded-Ssl`, `X-Original-URL`, `x-middleware-subrequest`)는 비운다. 그 밖의 헤더는 그대로 넘어간다. `Host`는 클라이언트 값 그대로다(TKIK001-D031 정정 절).

## Log (TKIK001-D034)

4개 서비스가 `${ARCHIVE_DATA_DIR}/logs/<서비스>/`에 파일로 쓰고 표준 출력에도 낸다. 컨테이너를 새로 만들어도 파일은 남는다. 개발 `/srv/data/aidev-tkik001/logs/`, 운영 `/srv/data/tkik001/logs/`.

| 서비스 | 파일 | 누가 쓰나 | 나누기·지우기 | 설정 위치 |
|---|---|---|---|---|
| backend | `backend/app.log`, `app-YYYY-MM-DD.log` | logback | logback (`maxHistory`, `totalSizeCap`) | `src/backend/src/main/resources/logback-spring.xml`, `application.yml`의 `logging.*`·`app.log.*` |
| frontend | `frontend/app.log` | 시작 명령의 `tee` (Next.js에 파일 기능이 없음) | logrotate 컨테이너 | `docker-compose.yml`의 `frontend.command` |
| nginx | `nginx/access.log`, `nginx/error.log` | nginx | logrotate 컨테이너 | `docker/nginx/nginx.conf`의 `access_log`·`error_log` |
| MySQL | `mysql/error.log`(표준 출력 전체), `mysql/slow.log`(켰을 때) | 시작 명령의 `tee`, mysqld | logrotate 컨테이너 | `docker-compose.yml`의 `mysql.entrypoint`·`command` |
| (정리) | `logs/.logrotate.status` | - | 한 시간마다: 날짜가 바뀌면 나누기(copytruncate, 어제 날짜 이름), 보관 일수 지난 날짜 파일 지우기, 서비스 폴더가 상한을 넘으면 오래된 날짜 파일부터 지우기 | `docker/logrotate/run.sh`, `docker-compose.yml`의 `logrotate` |

- **`.env` 값:** `LOG_RETENTION_DAYS`(기본 10), `LOG_MAX_SIZE_MB`(서비스마다, 기본 1024), `BACKEND_LOG_LEVEL`(기본 `INFO`), `NGINX_ERROR_LOG_LEVEL`(기본 `warn`), `MYSQL_SLOW_QUERY_LOG`(기본 `OFF`), `MYSQL_LONG_QUERY_TIME`(초, 기본 2). 바꾼 뒤 `docker compose up -d --wait`(바뀐 서비스가 다시 만들어진다).
- **폴더 준비(처음 한 번):** `sudo docker/logs/prepare.sh <데이터 폴더> "$(id -g)"`. 폴더 750·서비스 폴더 2750, 그룹은 소유자 계정이라 `sudo` 없이 읽고 다른 사용자는 못 읽는다. **준비하지 않고 띄우면 Docker가 root 폴더를 만들어 backend·frontend가 기동하지 않는다**(unhealthy, log에 `/logs/app.log`를 열 수 없다는 줄). log가 조용히 빠지지 않게 일부러 멈춘다(Sun&Moon 2026-12-03). `prepare.sh`를 실행하면 고쳐진다.
- **요청 번호:** nginx 접근 log 끝의 `rid=…`와 backend log의 `[rid=…]`가 같다. 한 요청을 번호로 찾는다: `grep <번호> logs/nginx/access*.log logs/backend/app*.log`.
- **남기지 않는 것:** 쿼리 문자열(검색어)은 nginx 접근 log·앱 log에 없다. nginx 오류 log에는 오류가 난 요청의 요청 줄이 남는다(TKIK001-D031 정정 절). MySQL 전체 쿼리 log는 켜지 않는다. 느린 쿼리 log는 SQL에 제목·검색어가 남을 수 있어 잠깐만 켠다.
- **백업하지 않는다.** `logs/`는 `contents/` 밖이라 문서 Git 이력에도 없다.
- **nginx 설정을 고쳤으면:** `nginx.conf`는 이미지의 템플릿 기능으로 읽으므로 reload가 아니라 `docker compose up -d --force-recreate nginx`. 허용 IP(`allow.conf`)는 지금처럼 reload.
- 최근 log는 지금처럼 `docker compose logs <서비스>`(Docker json-file, 컨테이너마다 10MB × 3개).
- MySQL 앱 계정 생성은 `[initdb]`로 시작하는 줄로 확인한다.

## 자주 고칠 곳

| 이런 요구 | 볼 곳 |
|---|---|
| 포트를 바꾸고 싶다 | `.env`의 `MYSQL_PORT`, `PUBLIC_PORT` |
| 허용 IP를 바꾸고 싶다 | `config/nginx/allow.conf` → `nginx -t` → `nginx -s reload` |
| 로그인 제한 횟수를 바꾸고 싶다 | `docker/nginx/nginx.conf`의 `limit_req_zone`·`burst`, 앱은 `app.auth.login-rate-limit-per-minute` |
| MySQL 설정을 더하고 싶다 | `docker-compose.yml`의 `mysql.command` |
| log 보관 일수·크기·수준을 바꾸고 싶다 | `.env`의 `LOG_*`, `BACKEND_LOG_LEVEL`, `NGINX_ERROR_LOG_LEVEL`, `MYSQL_SLOW_QUERY_LOG` (위 "Log") |
| 계정 권한을 바꾸고 싶다 | `docker/mysql/initdb/01-app-user.sh`. 바꾼 뒤 DB를 초기화해야 적용된다 |

## 의존하는 것

- Docker 29.x와 Docker Compose v5.x (dell-debian 확인, 2026-12-01)
- Docker 데이터 폴더 `/srv/docker-data` (볼륨 위치: `/srv/docker-data/volumes/tkik001_mysql-data/_data`)
