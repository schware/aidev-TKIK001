# Spring Boot 빈 DB migration·기동 확인

- 확인: 2026-12-01, AI Agent (claude_code), drafted_by: ai_agent
- 환경: dell-debian, Docker 29.9.2 / Compose v5.6.1, MySQL 8.4.13, eclipse-temurin 25, Spring Boot 4.2.0, Gradle 9.9.3
- 관련: DATA-01~04, DOC-08, TKIK001-D008, D012, 이슈 schware/aidev-TKIK001#1
- 완료 조건 중 "빈 DB에서 migration과 애플리케이션 기동이 된다"에 해당한다. Next.js 경유 호출(T-35 기본)은 별도 기록.

## 1. 단위 테스트 (파일↔DB 값 변환, DOC-08)

```bash
src/backend/scripts/gradle.sh test
```

- `BUILD SUCCESSFUL`, 테스트 40개, 실패 0, 건너뜀 0 (`build/test-results/test/*.xml` 집계)
- 대상: `FileDbValueConversionTest` — scope·type 왕복 변환, `team`·대문자·공백 거부, `owner_id` 숫자 검증, Tag 쉼표 감싸기와 규칙 위반 거부

## 2. 빈 DB에서 migration과 기동

빈 볼륨으로 시작한 `archive` DB(테이블 없음)에 backend를 처음 띄웠다.

```bash
docker compose build backend
docker compose up -d --wait backend
docker compose logs backend
```

```text
Schema history table `archive`.`flyway_schema_history` does not exist yet
Current version of schema `archive`: << Empty Schema >>
Migrating schema `archive` to version "1 - create users documents audit events"
Successfully applied 1 migration to schema `archive`, now at version v1
archive-api started version=0.0.1-SNAPSHOT db=mysql/archive schemaVersion=1 port=8080
```

- `ddl-auto: validate`를 통과했다(엔티티와 테이블 일치).

## 3. 확인한 값

| 항목 | 결과 |
|---|---|
| `GET http://127.0.0.1:8080/api/system/ping` | HTTP 200, `{"status":"ok","service":"archive-api","version":"0.0.1-SNAPSHOT","schemaVersion":"1",...}` |
| 테이블 | `audit_events`, `documents`, `flyway_schema_history`, `users` |
| `flyway_schema_history` | version 1, success 1 |
| FULLTEXT ngram 인덱스 `idx_ft_search` | 있음 (컬럼 3개) |
| 앱 계정 DDL | `CREATE TABLE` → `ERROR 1142 ... CREATE command denied` (DML만, Tech §2.5) |
| CHECK 제약 | `users.status='team'` → `ERROR 3819 Check constraint 'chk_users_status' is violated` |
| 재기동 | `Schema archive is up to date. No migration necessary.` |
| 컨테이너 실행 사용자 | `uid=10001(app)` (root 아님, D009) |
| 포트 바인딩 | `127.0.0.1:8080`, `127.0.0.1:3306`만 LISTEN |
| 요청 log | `method=GET path=/api/system/ping status=200 durationMs=214` |
| Docker log 보관 | mysql, backend 모두 `json-file`, `max-size:10m max-file:3` |
| backend healthcheck | `Up (healthy)` (`/actuator/health` UP) |

## 실패와 조치

- log 설정을 바꾸려고 컨테이너를 다시 만든 직후 ping이 `HTTP 000`(연결 거부)으로 실패했다. 원인: backend에 healthcheck가 없어서 `--wait`가 Spring Boot 기동 완료를 기다리지 않았다. 약 12초 뒤에는 성공했다.
- 조치: `docker-compose.yml`의 backend에 healthcheck를 넣었다(이미지에 curl이 없어 bash `/dev/tcp`로 `/actuator/health`를 확인). 다시 `up -d --wait` 후 바로 ping HTTP 200.
