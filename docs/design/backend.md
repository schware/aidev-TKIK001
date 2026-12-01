# backend (archive-api)

- 작성: 2026-12-01, AI Agent (claude_code), drafted_by: ai_agent
- 위치: `src/backend/`
- 관련: TKIK001-D007, D008, D012, D013, D014, D015, 이슈 schware/aidev-TKIK001#1, #3
- 갱신: 2026-12-02 D2 로그인·세션·CSRF (이슈 #3)

## 하는 일

문서 메타데이터, 사용자, 감사 이벤트를 MySQL에 저장하고 `/api/*` API를 제공하는 Spring Boot 서버다. 브라우저는 Next.js를 거쳐 들어온다(ARC-08). 권한 판단은 여기서만 한다(AUTHZ-02). Markdown 렌더링은 하지 않는다(ARC-09).

지금(D2)은 테이블, 엔티티, 파일↔DB 값 변환, 연결 확인 API, GitHub 로그인(소유자만)·세션·CSRF가 있다. 문서 API와 비로그인 공개 읽기는 D3~D5에서 더한다.

## 입력과 출력

| API | 하는 일 | 인증 |
|---|---|---|
| `GET /api/system/ping` | 상태, 버전, DB 스키마 버전, 서버 시각(UTC) | 없음 (문서 정보 없음) |
| `GET /api/auth/me` | 로그인 여부, GitHub ID, 로그인명, 역할. `XSRF-TOKEN` 쿠키를 만든다 | 없음 |
| `GET /api/auth/oauth2/authorization/github` | GitHub 로그인 시작 (GitHub로 302) | 없음 |
| `GET /api/auth/login/oauth2/code/github` | GitHub callback. 성공 → `/`, 거부 → `/?login=denied` | 없음 |
| `POST /api/auth/logout` | 로그아웃. 204 | CSRF 헤더 필요 |
| 그 밖의 `/api/**` | 로그인한 `ACTIVE` 소유자만. 아니면 401 | 필요 |
| `GET /actuator/health` | 컨테이너 healthcheck용. Next.js가 넘기지 않는 경로라 외부로 나가지 않는다 | 없음 |

## 기술

- Java 25, Spring Boot 4.2.0, Gradle 9.9.3 Kotlin DSL + Wrapper (D008, D012)
- Spring Web MVC, Spring Data JPA(Hibernate), Flyway, Bean Validation, Actuator, MySQL Connector/J
- 패키지: `io.github.schware.archive`

## 구조

| 위치 | 내용 |
|---|---|
| `db/migration/V1__create_users_documents_audit_events.sql` | 테이블 3개 (Tech §2.1~2.3 DDL 그대로) |
| `user/` | `User` 엔티티, `Role`, `AccountStatus` (DATA-01) |
| `document/` | `Document` 엔티티(DATA-02), 값 변환 `DocumentScope`, `DocumentType`, `OwnerIds`, `Keywords` (DOC-08) |
| `audit/` | `AuditEvent` 엔티티, 이벤트 종류 (DATA-03). 추가만 하고 수정·삭제 없음 |
| `common/value/` | 파일 표기 enum 공통 변환 `FileValueEnum`, `InvalidFileValueException` |
| `common/web/RequestLoggingFilter` | 요청 log |
| `common/StartupLogger` | 시작·종료 log |
| `system/` | `SystemController`(ping), `AppInfo`(버전·스키마 버전) |
| `auth/SecurityConfig` | 접근 규칙, OAuth2 로그인 경로, CSRF, 로그아웃, 401 처리 |
| `auth/OwnerOnlyOAuth2UserService` | GitHub 사용자 정보에서 숫자 `id`를 꺼내 소유자만 통과 (AUTH-01, AUTH-02) |
| `auth/BootstrapAdminInitializer` | 시작할 때 사용자 테이블이 비어 있으면 소유자 ADMIN 생성 (AUTH-05) |
| `auth/AccountStatusFilter` | 로그인한 요청마다 DB에서 `ACTIVE` 확인. 아니면 세션을 끊고 401 (AUTH-04) |
| `auth/AuthController` | `/api/auth/me` |
| `auth/AuthProperties` | `app.auth.base-url`, `app.auth.bootstrap-admin-github-id`. 없으면 시작 실패 |
| `user/UserRepository` | 사용자 저장소 |

### 로그인 흐름 (D013, D014)

1. 화면의 "GitHub로 로그인" 링크 → `/api/auth/oauth2/authorization/github` (Next.js가 넘김) → Spring Boot가 `ARCHIVE_SESSION` 세션을 만들고 GitHub로 302. callback 주소는 `APP_BASE_URL` + `/api/auth/login/oauth2/code/github`로 고정이고, 요청에 넣은 주소는 쓰지 않는다(SEC-04).
2. GitHub 로그인 → callback → `OwnerOnlyOAuth2UserService`:
   - GitHub `id` ≠ `BOOTSTRAP_ADMIN_GITHUB_ID` → 거부(`not_owner`). 사용자 행을 만들지 않는다.
   - 소유자 행이 없음 → 거부(`owner_not_provisioned`). 로그인으로 행을 만들지 않는다.
   - 소유자가 `ACTIVE`가 아님 → 거부(`account_disabled`).
   - 통과 → 표시용 로그인명만 갱신. 권한은 DB의 역할(`ROLE_ADMIN`)에서만 나온다.
3. 성공 → `/`로 302(상대 주소). 거부 → `/?login=denied`. 이동할 주소를 요청에서 받지 않는다.
4. 이후 요청마다 `AccountStatusFilter`가 DB에서 상태를 다시 본다.
5. 세션은 메모리에 있다(D014). backend를 재기동하면 다시 로그인해야 한다.

### 세션과 CSRF (SEC-03)

| 쿠키 | 속성 | 용도 |
|---|---|---|
| `ARCHIVE_SESSION` | `HttpOnly`, `SameSite=Lax`, `Secure`는 `SESSION_COOKIE_SECURE`(지금 false, D004) | 로그인 세션 |
| `XSRF-TOKEN` | JavaScript가 읽을 수 있음 | 화면이 읽어 `X-XSRF-TOKEN` 헤더로 보낸다 |

- `SameSite=Lax`인 이유: GitHub에서 돌아오는 callback(다른 사이트에서 온 최상위 GET)에도 세션 쿠키가 실려야 OAuth `state` 확인이 된다. `Strict`면 로그인이 실패한다.
- GET이 아닌 요청은 `X-XSRF-TOKEN` 헤더가 쿠키 값과 같아야 한다(`csrf.spa()`). 없거나 틀리면 403.
- 403은 `/error`로 넘기지 않고 바로 응답한다. `/error`는 로그인 없이 열어 둔다(막으면 오류가 401로 바뀌어 보인다).
- `server.tomcat.use-relative-redirects=true`: 리디렉션 Location을 상대 경로로 보내 내부 주소(`backend:8080`)가 브라우저에 새지 않게 한다.

### 파일↔DB 값 변환 (DOC-08)

| 항목 | 파일 | DB | 클래스 |
|---|---|---|---|
| 공개 범위 | `private`, `public` | `PRIVATE`, `PUBLIC` | `DocumentScope` |
| 유형 | `thought`, `design`, `decision` | `THOUGHT`, `DESIGN`, `DECISION` | `DocumentType` |
| 소유자 | `owner_id` 문자열 | `owner_github_id` BIGINT | `OwnerIds` |
| Tag | `keywords` 목록 | `",a,b,"` | `Keywords` |

- 파일 값은 정확히 같은 표기만 받는다. 대문자, 앞뒤 공백, 옛 `team`은 `InvalidFileValueException`.
- `Keywords`는 이미 정규화된 Tag만 받는다. 입력 정규화(소문자화, 공백→하이픈)는 D4(DOC-05)에서 저장 전에 한다.
- DB 쪽 enum은 `@Enumerated(EnumType.STRING)`으로 이름(대문자)을 그대로 저장한다.

## 실행 방법

서버에 Java가 없다. 빌드·테스트는 컨테이너 안에서 한다(Sun&Moon, 2026-12-01).

```bash
src/backend/scripts/gradle.sh --with-docker test   # 전체 테스트. DB 테스트는 Testcontainers MySQL (D015)
src/backend/scripts/gradle.sh test                 # Docker 소켓 없이. DB 테스트는 실패한다
src/backend/scripts/gradle.sh bootJar     # jar 빌드

docker compose build backend              # 이미지 빌드 (Dockerfile 안에서 Gradle 빌드)
docker compose up -d --wait               # MySQL → backend 순서로 시작, healthy까지 대기
docker compose logs -f backend            # log 보기
docker compose stop backend               # 멈춤
```

- 테스트 결과: `src/backend/build/reports/tests/test/index.html`
- `--with-docker`는 Gradle 컨테이너에 Docker 소켓을 넘긴다. 그 컨테이너는 서버 root와 같은 권한을 얻을 수 있으므로 테스트할 때만 쓴다(D015).
- 테스트용 MySQL은 `src/test/.../TestcontainersConfiguration`이 띄운다. 테스트 JVM 하나에 컨테이너 하나, 데이터는 tmpfs(디스크에서는 시작이 2분을 넘겨 실패한 적이 있다). 처음 실행 기준 전체 약 3분.
- 테스트 설정(가짜 값)은 `src/test/resources/application-test.properties`.
- Gradle 캐시: `src/backend/.gradle-home/` (Git 제외). 지워도 다시 받는다.

## 설정

`application.yml`이 환경 변수를 읽는다. 값은 `.env` → `docker-compose.yml` → 컨테이너 환경 변수로 들어온다.

| 환경 변수 | 설명 |
|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | DB 위치. Compose 안에서는 `mysql:3306/archive` |
| `DB_APP_USER`, `DB_APP_PASSWORD` | 앱 계정 (DML만) — 비밀값, `.env` |
| `DB_MIGRATION_USER`, `DB_MIGRATION_PASSWORD` | Flyway 계정 (스키마 변경) — 비밀값, `.env` |
| `SERVER_PORT` | 기본 8080 |
| `APP_BASE_URL` | 브라우저가 보는 Next.js 주소. 개발 `http://localhost:3000`. callback URL을 만든다(AUTH-08) |
| `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET` | 개발용 GitHub OAuth App — 비밀값, `.env` |
| `BOOTSTRAP_ADMIN_GITHUB_ID` | 소유자 GitHub 숫자 ID. 로그인 허용 기준이자 bootstrap ID |
| `SESSION_COOKIE_SECURE` | 기본 false (D004) |
| `SESSION_TIMEOUT` | 기본 30m (D014) |

- `ddl-auto: validate`: 스키마는 Flyway만 바꾸고, Hibernate는 엔티티와 테이블이 맞는지만 본다. 다르면 기동이 실패한다.
- DB 세션과 Hibernate 시간대는 UTC(DOC-07).
- Flyway는 DB 연결을 12번(5초 간격) 재시도하고, 끝내 실패하면 기동을 멈춘다(OPS-02).
- `server.forward-headers-strategy: none`: 전달 헤더를 신뢰하지 않는다(SEC-04). D10(T-35)에서 다시 본다.
- 컨테이너는 uid 10001(`app`)로 실행한다(D009 위험 완화).

## Log

- 표준 출력으로 남기고 Docker json-file이 모은다. 컨테이너마다 10MB × 3개까지 보관한다(code-standards §1, Sun&Moon 2026-12-01). 운영(lenovo-debian) 보관 기간은 D11 전에 정한다.
- 보기: `docker compose logs backend`
- 기본 Level `INFO`.

| 무엇을 보면 되나 | log |
|---|---|
| 시작 | `archive-api started version=... db=mysql/archive schemaVersion=1 port=8080` |
| 종료 | `archive-api stopping` |
| migration | `DbMigrate` 줄: `Successfully applied N migration` 또는 `No migration necessary` |
| 요청 | `method=GET path=/api/system/ping status=200 durationMs=12` (5xx는 ERROR). Spring Security보다 먼저 돌아서 로그인·로그아웃·401·403도 남는다 |
| bootstrap | `bootstrap admin created (users table was empty)` / ACTIVE ADMIN이 없으면 WARN `no ACTIVE ADMIN user exists` |
| 로그인 | 성공 `login accepted githubId=... role=ADMIN`, 거부 WARN `login rejected reason=not_owner` 등 |
| 세션 차단 | WARN `session rejected: account missing or not ACTIVE path=...` |

- 쿼리 문자열, 헤더, 쿠키, 요청 본문, DB 계정·비밀번호, OAuth 토큰·code·state, 세션 ID는 남기지 않는다. 거부된 다른 GitHub 계정의 정보도 남기지 않는다.

## 자주 고칠 곳

| 이런 요구 | 볼 곳 |
|---|---|
| 테이블·컬럼 변경 | `db/migration/`에 새 `V{n}__*.sql` 추가 (기존 파일은 고치지 않는다) + 해당 엔티티 |
| 파일↔DB 값 추가 (예: 새 유형) | enum(`DocumentType` 등) + migration의 CHECK 제약 + `FileDbValueConversionTest` |
| Tag 규칙 변경 | `Keywords` |
| 요청 log 형식 | `RequestLoggingFilter` |
| DB 연결 재시도 | `application.yml`의 `spring.flyway.connect-retries` |
| 로그인 없이 열 API 추가 (예: 공개 문서 읽기) | `SecurityConfig`의 `permitAll` 목록 |
| 로그인 허용 규칙 | `OwnerOnlyOAuth2UserService` |
| 세션 시간 | `.env`의 `SESSION_TIMEOUT` |

## 의존하는 것

- MySQL 8.4 (`docker-compose.yml`의 `mysql`, `docs/design/dev-environment.md`)
- GitHub OAuth (`github.com/login/oauth/*`, `api.github.com/user`). 개발용 OAuth App은 callback `http://localhost:3000/api/auth/login/oauth2/code/github`
- 이미지: `eclipse-temurin:25-jdk`(빌드), `eclipse-temurin:25-jre`(실행)
- Maven Central (빌드 시 의존성 다운로드)
