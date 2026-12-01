# backend (archive-api)

- 작성: 2026-12-01, AI Agent (claude_code), drafted_by: ai_agent
- 위치: `src/backend/`
- 관련: TKIK001-D007, D008, D012, 이슈 schware/aidev-TKIK001#1

## 하는 일

문서 메타데이터, 사용자, 감사 이벤트를 MySQL에 저장하고 `/api/*` API를 제공하는 Spring Boot 서버다. 브라우저는 Next.js를 거쳐 들어온다(ARC-08). 권한 판단은 여기서만 한다(AUTHZ-02). Markdown 렌더링은 하지 않는다(ARC-09).

지금(D1)은 테이블, 엔티티, 파일↔DB 값 변환, 연결 확인 API만 있다. 로그인·인가는 D2, 문서 API는 D3~D5에서 더한다.

## 입력과 출력

| API | 하는 일 | 인증 |
|---|---|---|
| `GET /api/system/ping` | 상태, 버전, DB 스키마 버전, 서버 시각(UTC) | 없음 (문서 정보 없음) |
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
src/backend/scripts/gradle.sh test        # 단위 테스트 (eclipse-temurin:25-jdk 컨테이너)
src/backend/scripts/gradle.sh bootJar     # jar 빌드

docker compose build backend              # 이미지 빌드 (Dockerfile 안에서 Gradle 빌드)
docker compose up -d --wait               # MySQL → backend 순서로 시작, healthy까지 대기
docker compose logs -f backend            # log 보기
docker compose stop backend               # 멈춤
```

- 테스트 결과: `src/backend/build/reports/tests/test/index.html`
- Gradle 캐시: `src/backend/.gradle-home/` (Git 제외). 지워도 다시 받는다.

## 설정

`application.yml`이 환경 변수를 읽는다. 값은 `.env` → `docker-compose.yml` → 컨테이너 환경 변수로 들어온다.

| 환경 변수 | 설명 |
|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME` | DB 위치. Compose 안에서는 `mysql:3306/archive` |
| `DB_APP_USER`, `DB_APP_PASSWORD` | 앱 계정 (DML만) — 비밀값, `.env` |
| `DB_MIGRATION_USER`, `DB_MIGRATION_PASSWORD` | Flyway 계정 (스키마 변경) — 비밀값, `.env` |
| `SERVER_PORT` | 기본 8080 |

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
| 요청 | `method=GET path=/api/system/ping status=200 durationMs=12` (5xx는 ERROR) |

- 쿼리 문자열, 헤더, 쿠키, 요청 본문, DB 계정·비밀번호는 남기지 않는다.

## 자주 고칠 곳

| 이런 요구 | 볼 곳 |
|---|---|
| 테이블·컬럼 변경 | `db/migration/`에 새 `V{n}__*.sql` 추가 (기존 파일은 고치지 않는다) + 해당 엔티티 |
| 파일↔DB 값 추가 (예: 새 유형) | enum(`DocumentType` 등) + migration의 CHECK 제약 + `FileDbValueConversionTest` |
| Tag 규칙 변경 | `Keywords` |
| 요청 log 형식 | `RequestLoggingFilter` |
| DB 연결 재시도 | `application.yml`의 `spring.flyway.connect-retries` |

## 의존하는 것

- MySQL 8.4 (`docker-compose.yml`의 `mysql`, `docs/design/dev-environment.md`)
- 이미지: `eclipse-temurin:25-jdk`(빌드), `eclipse-temurin:25-jre`(실행)
- Maven Central (빌드 시 의존성 다운로드)
