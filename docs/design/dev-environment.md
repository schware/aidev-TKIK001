# 개발 환경 (dell-debian)

- 작성: 2026-12-01, AI Agent (claude_code), drafted_by: ai_agent
- 관련: TKIK001-D002, D009, D010, D011, D012, D018, 이슈 schware/aidev-TKIK001#1, #7
- 갱신: 2026-12-02 문서 데이터 폴더 (D018, 이슈 #7)

## 하는 일

dell-debian에서 개발용 컨테이너(MySQL 8.4, Spring Boot, Next.js)를 Docker Compose 파일 하나로 띄운다.

## 구성

| 서비스 | 이미지 | 열린 포트 | 데이터 |
|---|---|---|---|
| `mysql` | `mysql:8.4` | `127.0.0.1:${MYSQL_PORT}` (기본 3306) | named volume `tkik001_mysql-data` (D011) |
| `backend` | `tkik001/archive-api:dev` (`src/backend/Dockerfile`) | `127.0.0.1:${BACKEND_PORT}` (기본 8080) | bind mount `${ARCHIVE_DATA_DIR}/contents` → `/data/contents` (D018). 설명: `docs/design/backend.md` |
| `frontend` | `tkik001/frontend:dev` (`src/frontend/Dockerfile`) | `127.0.0.1:${FRONTEND_PORT}` (기본 3000) | 없음. 설명: `docs/design/frontend.md` |

시작 순서: `mysql`(healthy) → `backend`(healthy) → `frontend`. `docker compose up -d --wait`로 셋 다 healthy가 될 때까지 기다린다.

- 문서 데이터 폴더 (D018): 서버 `/srv/data/aidev-tkik001/contents`(`.env`의 `ARCHIVE_DATA_DIR`, 기본값 같음). 코드 저장소 밖이다. 처음 한 번 만든다.

  ```bash
  sudo mkdir -p /srv/data/aidev-tkik001/contents/{private,public,.archive}
  sudo chown -R 10001:10001 /srv/data/aidev-tkik001/contents
  ```

  소유자가 컨테이너 사용자(uid 10001)라서 서버 계정은 읽기만 한다. 폴더가 없으면 backend가 시작하지 않는다(`contents root does not exist`). 개발 DB와 달리 지우면 안 되는 원본이다.
- Docker는 root 데몬이다(D010). 포트는 `127.0.0.1`에만 연다(D009, SEC-01).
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
| `BACKEND_PORT`, `FRONTEND_PORT` | `.env` | 호스트 포트 (`127.0.0.1`) |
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

## Log

- `docker compose logs <서비스>`로 본다. MySQL 앱 계정 생성은 `[initdb]`로 시작하는 줄로 확인한다.
- 모든 서비스: Docker json-file, 컨테이너마다 10MB × 3개까지 보관(`docker-compose.yml`의 `x-logging`, code-standards §1, Sun&Moon 2026-12-01).

## 자주 고칠 곳

| 이런 요구 | 볼 곳 |
|---|---|
| 포트를 바꾸고 싶다 | `.env`의 `MYSQL_PORT` |
| MySQL 설정을 더하고 싶다 | `docker-compose.yml`의 `mysql.command` |
| 계정 권한을 바꾸고 싶다 | `docker/mysql/initdb/01-app-user.sh`. 바꾼 뒤 DB를 초기화해야 적용된다 |

## 의존하는 것

- Docker 29.x와 Docker Compose v5.x (dell-debian 확인, 2026-12-01)
- Docker 데이터 폴더 `/srv/docker-data` (볼륨 위치: `/srv/docker-data/volumes/tkik001_mysql-data/_data`)
