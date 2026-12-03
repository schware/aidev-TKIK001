---
title: "AI Thinking Archive v0.9.1 - Technical Specification & KPI"
status: draft
version: "0.9.1"
based_on: "0.9.0"
created_at: "2026-12-01"
drafted_by: mixed
description: "소유자 1명 개인 아카이브 MVP의 기술 스택, 저장 모델, 공개/비공개 권한, 검색 인덱스, 테스트 카탈로그 및 KPI 기술 기준"
---

# AI Thinking Archive v0.9.1 - Technical Specification & KPI

> 본 문서는 [v0.9.1 Master](./ai-thinking-archive-v0.9.1-master.md)의 기술·측정 파생 문서다. 요구사항은 Master에서만 정의한다. 이 문서는 DDL, 값 표기 대응, 테스트 카탈로그(T), 성능 목표, KPI(K)의 원본이다. 충돌 시 Master를 우선한다.
>
> 2026-12-01에 TKIK001-D005~D008(공개 문서, 개인 MVP 범위, Next.js 화면 서버, Spring Boot 4.2)에 맞춰 고쳤다. 테스트 ID는 그대로 두고, 빠진 테스트는 "삭제"로 표시했다.
>
> 2026-12-01에 §1을 TKIK001-D009~D012(Docker + Compose, dell-debian Docker·MySQL 데이터, Gradle Kotlin DSL)와 D1 구현 결과에 맞춰 고쳤다.

## 1. 기술 스택 및 실행 형태

- Java 25 LTS, Spring Boot 4.2.x, Spring Security, OAuth2 Client (GitHub) — [TKIK001-D008](../../records/07.decision/TKIK001-D008.md). spring.io에서 4.2.x 무상 지원 종료 2027-12-31, Java 17~27 호환을 확인했다([증거](../evidence/2026-12-01-spring-boot-4.2-java25.md), 2026-12-01). D1 시점 4.2.0.
- 빌드: Gradle Kotlin DSL + Gradle Wrapper(D1 시점 9.9.3) — [TKIK001-D012](../../records/07.decision/TKIK001-D012.md). 서버에 Java를 설치하지 않고 빌드·테스트를 컨테이너(`eclipse-temurin:25-jdk`) 안에서 한다(Sun&Moon, 2026-12-01).
- MySQL 8.4, Spring Data JPA, Flyway (DATA-04)
- SnakeYAML Safe Loader: Spring Boot의 Front Matter 파싱·검증 (DOC-06, SEC-05)
- 화면: Next.js(D1 시점 최신 안정판 16.4.6) + React 19 + TypeScript, Node.js 24 LTS — [TKIK001-D001](../../records/07.decision/TKIK001-D001.md), [TKIK001-D007](../../records/07.decision/TKIK001-D007.md). UI 라이브러리는 미정.
- Markdown → HTML 렌더링과 HTML 정제: Next.js (ARC-09). 라이브러리는 구현 때 정하고 T-14로 검증한다.
- Docker + Docker Compose(Next.js, Spring Boot, MySQL 컨테이너), Linux Native `git` 및 `flock` (OPS-01, STO-09) — [TKIK001-D009](../../records/07.decision/TKIK001-D009.md). 컨테이너 안 앱은 root가 아닌 사용자로 실행하고, 포트는 `127.0.0.1`에만 연다. 백업 Timer를 systemd Timer로 둘지는 D009 미해결 질문 4다.
- 개발은 dell-debian, 운영은 lenovo-debian이다([TKIK001-D002](../../records/07.decision/TKIK001-D002.md)). dell-debian은 Docker root 데몬([TKIK001-D010](../../records/07.decision/TKIK001-D010.md)), MySQL 데이터는 Docker named volume([TKIK001-D011](../../records/07.decision/TKIK001-D011.md))이다. lenovo-debian의 실행 방식과 데이터 위치는 D11 전에 정한다(D010·D011 미해결 질문).
- Spring Boot·Next.js 각 단일 인스턴스(ARC-07). DuckDNS 도메인 + 전용 포트 + IP 허용 목록으로 접속하고 HTTP로 운용한다(SEC-01, [TKIK001-D003](../../records/07.decision/TKIK001-D003.md), [TKIK001-D004](../../records/07.decision/TKIK001-D004.md)).
- 외부 AI API 호출·문서 전송 없음 (SRCH-05)

## 2. 저장 모델 및 DDL 기준

다음 DDL은 논리 기준이다. 환경별 SQL 타입·인덱스·migration은 실제 MySQL 8.4에서 검증하고 Flyway로 적용한다(DATA-04). 모든 시간은 앱에서 UTC로 기록한다(DOC-07).

### 2.1 사용자

요구사항: DATA-01, AUTH-01, AUTH-02, AUTH-04, AUTH-05

```sql
CREATE TABLE users (
    github_id BIGINT NOT NULL PRIMARY KEY,
    login VARCHAR(100) NULL,
    role VARCHAR(16) NOT NULL DEFAULT 'ADMIN',
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT chk_users_role CHECK (role IN ('ADMIN')),
    CONSTRAINT chk_users_status CHECK (status IN ('ACTIVE', 'DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

- 사용자 테이블이 비어 있는 최초 설치에서 `BOOTSTRAP_ADMIN_GITHUB_ID` 사용자만 `ADMIN/ACTIVE`로 생성한다. 이 설정은 기존 행의 상태/역할을 매 시작마다 덮어쓰지 않는다(AUTH-05).
- OAuth 로그인에서 GitHub ID가 소유자 ID와 다르면 로그인을 거부하고 행을 만들지 않는다(AUTH-02).
- 사용자 행은 있지만 `ACTIVE` ADMIN이 없는 복구는 기동 시 자동 처리하지 않는다. 제한된 오프라인 복구 명령만 사용한다(AUTH-05, [Impl-Ops §7](./ai-thinking-archive-v0.9.1-impl-ops.md#계정-db-유실)).
- 계정 상태 변경(`DISABLED`)은 운영 절차로 하고 운영 기록에 남긴다. 기존 세션도 요청마다 계정 상태를 재검증한다(AUTH-04).
- GitHub 로그인명은 바뀔 수 있으므로 권한 키로 쓰지 않는다(AUTH-01). 불필요한 이메일은 수집하지 않는다.

### 2.2 문서 검색 인덱스

요구사항: DATA-02, DOC-04, SRCH-03

```sql
CREATE TABLE documents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    uuid CHAR(36) NOT NULL UNIQUE,
    file_path VARCHAR(512) NOT NULL UNIQUE,
    owner_github_id BIGINT NOT NULL,
    scope VARCHAR(16) NOT NULL,
    title VARCHAR(255) NOT NULL,
    type VARCHAR(30) NOT NULL,
    summary TEXT,
    keywords VARCHAR(1000),
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT chk_documents_scope CHECK (scope IN ('PRIVATE', 'PUBLIC')),
    -- type: document_types.code를 가리키는 소문자 코드, utf8mb4_bin (V3 migration, TKIK001-D033). CHECK 대신 FK
    CONSTRAINT fk_documents_type FOREIGN KEY (type) REFERENCES document_types (code) ON DELETE RESTRICT,
    CONSTRAINT fk_documents_owner FOREIGN KEY (owner_github_id)
        REFERENCES users(github_id) ON DELETE RESTRICT,
    INDEX idx_owner_scope_updated (owner_github_id, scope, updated_at DESC),
    INDEX idx_scope_updated (scope, updated_at DESC),
    FULLTEXT INDEX idx_ft_search (title, summary, keywords) WITH PARSER ngram
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

- 본문은 DB에 저장하지 않는다. 문서 UUID와 상대 파일 경로는 서버가 관리한다(DATA-02, DOC-02).
- 문서 유형 공통코드 `document_types(code PK, display_name, body_template, sort_order, use_yn)`. 지우지 않고 `use_yn`으로 사용 중지한다. Re-index가 표에 없는 코드를 만나면 자동 등록한다(TKIK001-D033). 유형 정보는 md 파일에 없어 DB를 잃으면 다시 입력한다(받아들임, D033 결론 10).
- `version`은 낙관적 버전 검사에 쓴다(STO-07).
- Re-index에서 `owner_id`가 소유자 ID와 다른 파일은 사전 검증 실패다. 사용자 행을 새로 만들지 않는다(IDX-04).
- 제목 1~200자, 요약 최대 1,000자, 본문 포함 파일 최대 1 MiB를 서버 입력 검증과 Re-index 모두에서 강제한다(DOC-04, DOC-06).
- 모든 사용자 제공 SQL 값은 파라미터 바인딩한다. 권한 조건은 쿼리 단계에서 적용한다(SRCH-01).

### 2.3 감사 이벤트

요구사항: DATA-03, STO-01, STO-03, STO-05

```sql
CREATE TABLE audit_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_type VARCHAR(32) NOT NULL,
    actor_github_id BIGINT NULL,
    target_type VARCHAR(16) NOT NULL,
    target_id VARCHAR(64) NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    INDEX idx_audit_target_time (target_type, target_id, occurred_at),
    INDEX idx_audit_actor_time (actor_github_id, occurred_at),
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_github_id)
        REFERENCES users(github_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

| 이벤트 | 발생 요구사항 |
|---|---|
| `DOCUMENT_CREATED`, `DOCUMENT_UPDATED` | STO-01 (유형 변경 포함, STO-04) |
| `DOCUMENT_PUBLISHED`, `DOCUMENT_UNPUBLISHED` | STO-03 |
| `DOCUMENT_ARCHIVED` | STO-05 |

- 가입·승인 이벤트(`USER_SIGNED_UP`, `USER_APPROVED`, `USER_REJECTED`)와 팀 공유 이벤트(`DOCUMENT_SHARED`, `DOCUMENT_UNSHARED`)는 삭제했다(D005, D006).
- 계정 상태 변경, ADMIN 역할 변경, bootstrap 오프라인 복구는 앱 기능이 아니므로 감사 이벤트가 아니라 운영 기록에 남긴다(AUTH-04, AUTH-05).
- 문서 본문, 비밀값, 불필요한 검색어는 감사 이벤트에 넣지 않는다. 비로그인 방문자의 공개 문서 읽기는 기록하지 않는다.
- 애플리케이션은 이벤트 수정·삭제를 제공하지 않는다. 이는 법적·변조 방지 감사 시스템을 의미하지 않는다.

### 2.4 파일과 DB의 값 표기 대응 (DOC-08)

| 항목 | 파일 (Front Matter) | DB |
|---|---|---|
| 공개 범위 | `private`, `public` | `PRIVATE`, `PUBLIC` |
| 유형 | 코드 (예: `thought`, `query`) | 같은 소문자 코드 (변환 없음, TKIK001-D033) |
| 소유자 | `owner_id` (문자열) | `owner_github_id` (BIGINT) |
| Tag | `keywords` (YAML 목록) | `keywords` (쉼표로 감싼 정규화 문자열, §3.2) |

애플리케이션이 저장과 Re-index에서 양방향으로 변환한다. 표에 없는 값(옛 `team` 포함)은 거부한다(IDX-03). 유형은 예외다: 저장은 유형 표에 있는 코드만 받고, Re-index는 모양이 맞는 모르는 코드를 유형 표에 등록한다(TKIK001-D033 결론 6).

### 2.5 DB 권한 및 백업

요구사항: OPS-06, DATA-05

- 애플리케이션 DB 계정에는 필요한 SELECT/INSERT/UPDATE/DELETE 권한만 부여한다. 스키마 변경과 사용자 계정 생성은 배포 계정으로 수행한다.
- 문서 인덱스는 Markdown에서 다시 만들 수 있지만 사용자·역할·감사 테이블은 그렇지 않다(ARC-02).
- 계정·역할 변경 후와 최소 하루 한 번, 해당 DB를 lenovo-debian 밖의 별도 위치에 암호화 백업한다. 백업 위치는 미결이다(D002 미해결 질문).
- 백업 복원 후 소유자 계정 상태를 검증하기 전에는 로그인을 활성화하지 않는다. Git 원격에는 권한 DB 백업을 올리지 않는다.

## 3. 권한을 적용한 검색 전략

### 3.1 소유자·공개 필터

요구사항: SRCH-01, AUTHZ-01~03

- 로그인한 소유자: `owner_github_id = :ownerId` (`PRIVATE`, `PUBLIC` 모두)
- 비로그인 요청: `scope = 'PUBLIC'`만. 비공개 문서는 UUID를 알아도 "없음(404)"으로 응답해 존재를 드러내지 않는다(AUTHZ-03).
- 소유자의 모든 조회·목록·검색·Tag 집계에서 계정 상태 `ACTIVE`를 먼저 검증한다(AUTH-04, AUTHZ-02).
- 비로그인 요청에도 목록·Tag·검색 API를 연다([TKIK001-D024](../../records/07.decision/TKIK001-D024.md)). 위 `PUBLIC` 조건을 쿼리 단계에 적용한다.
- 권한 판단은 Spring Boot에서만 한다. Next.js는 API 결과만 보여 준다(ARC-08).

### 3.2 Tag 및 통합 검색

요구사항: SRCH-02~04, DOC-05

- Tag 저장 값은 쉼표로 감싼 정규화 문자열을 사용한다. Exact Match 예: `keywords LIKE CONCAT('%,', :escapedTag, ',%') ESCAPE '\\'`. Tag에 `_`가 허용되므로(TKIK001-D017) `:escapedTag`는 `\`, `%`, `_`를 `\`로 이스케이프한 값이어야 한다. 이스케이프하지 않으면 `ORDER_ITEM` 검색에 `ORDERXITEM`도 걸린다. `_`가 든 Tag 검색 테스트로 확인한다(T-17). DB 정렬 규칙이 `_ci`라 대소문자는 구별하지 않는다. `.`는 LIKE 와일드카드가 아니다.
- Full-text: `MATCH(title, summary, keywords) AGAINST(:query IN BOOLEAN MODE)`와 권한·scope 조건을 함께 적용한다. `:query`는 사용자 입력이 아니라 서버가 만든 검색식이다: 단어 앞뒤 명령 글자 제거, 2글자 미만 단어 제외, 단어마다 `+"단어"`(모두 포함), 100자·5단어 상한([TKIK001-D025](../../records/07.decision/TKIK001-D025.md)). ngram은 2글자 단위라 1글자 단어는 찾지 못한다(`ngram_token_size=2`, 2026-12-02 확인).
- MySQL ngram 설정과 인덱스는 신규 설치뿐 아니라 기존 데이터 migration에서도 검증한다.
- 고정 검색 데이터셋은 20개 쿼리와 쿼리별 기대 문서 ID 하나를 포함한다. Top-5 결과 안에 기대 문서가 있는 쿼리 비율을 계산한다. 목표 80%는 최소 16/20 성공이다(SRCH-04, T-29).
- 데이터셋 파일은 `docs/evidence/search-cases-v0.9.csv`로 관리한다. 아직 마련되지 않았다면 검색 성능 주장을 완료로 표시하지 않는다.

## 4. 테스트 카탈로그

이 표가 테스트의 원본이다. 각 테스트는 검증하는 요구사항 ID와 결과를 담는 증거([Impl-Ops §8](./ai-thinking-archive-v0.9.1-impl-ops.md#8-테스트-증거-및-릴리스-판정))를 적는다. 2026-12-01 변경으로 내용이 바뀐 테스트는 "(변경)", 빠진 테스트는 "(삭제)"로 표시한다.

### 4.1 로그인 및 권한

| ID | 검증 내용 | 요구사항 | 증거 |
|---|---|---|---|
| T-01 | (변경) 비로그인 요청이 공개 문서 읽기 API를 뺀 모든 문서·검색·관리 경로에서 차단된다. | AUTHZ-02, AUTHZ-03 | EV-01 |
| T-02 | (변경) 소유자가 아닌 GitHub 계정의 OAuth 로그인이 거부되고 사용자 행이 생기지 않는다. | AUTH-01, AUTH-02 | EV-01, EV-02 |
| T-03 | (변경) `DISABLED` 소유자 계정과 만료 전 기존 세션이 문서·검색·Tag에 접근하지 못한다. | AUTH-04 | EV-01, EV-02 |
| T-04 | (삭제) ADMIN 가입 승인·거부 — 가입 흐름이 없다(D006). | — | — |
| T-05 | CSRF 토큰 없는 변경 요청이 거부된다(세션 쿠키 + CSRF 헤더). 배포 주소와 다른 OAuth callback·허용되지 않은 리디렉션이 거부된다. | SEC-03, SEC-04, AUTH-08 | EV-01 |
| T-06 | bootstrap ADMIN만 생성되고, 요청 파라미터가 관리자 권한을 얻지 못한다. bootstrap 설정이 기존 행의 상태/역할을 덮어쓰지 않는다. | AUTH-05 | EV-02 |
| T-07 | (변경) 비로그인 공개 API가 `PUBLIC` 문서만 주고, 비공개 문서 UUID 직접 조회에는 404를 준다. 응답에 비공개 문서의 개수·Tag·UUID가 없다. | AUTHZ-03, ARC-03 | EV-01 |
| T-08 | (변경) 로그인 시작·callback 경로에 nginx IP당 1분 20번(한꺼번에 6번), 앱 전체 기준 1분 30번 제한이 적용된다. 조작한 `X-Forwarded-For`나 %-인코딩한 경로로 피할 수 없다([TKIK001-D030](../../records/07.decision/TKIK001-D030.md), [TKIK001-D031](../../records/07.decision/TKIK001-D031.md)). | SEC-02 | EV-01 |

### 4.2 문서 격리와 공개

| ID | 검증 내용 | 요구사항 | 증거 |
|---|---|---|---|
| T-09 | (변경) 비로그인 요청과 소유자가 아닌 계정이 비공개 문서 UUID로 직접 조회·수정·보관하지 못한다. | AUTHZ-01, AUTHZ-02, ARC-04 | EV-01 |
| T-10 | (변경) 비로그인 요청의 목록·검색·Tag 개수에서 비공개 문서의 존재나 메타데이터가 새지 않는다(OPEN-10으로 API를 열 경우). | AUTHZ-02, ARC-03, SRCH-01, SRCH-02 | EV-01 |
| T-11 | (변경) 비로그인 요청이 공개 문서를 수정·보관·공개 해제하지 못한다. | AUTHZ-01, AUTHZ-02 | EV-01 |
| T-12 | (변경) 공개·공개 해제는 소유자만 할 수 있고, 공개할 때 확인 동작을 거치며, 서버가 Front Matter(`scope`)를 다시 만들고 `DOCUMENT_PUBLISHED`/`DOCUMENT_UNPUBLISHED`를 남긴다. | STO-03, DOC-03, ARC-05 | EV-01 |

### 4.3 입력 방어

| ID | 검증 내용 | 요구사항 | 증거 |
|---|---|---|---|
| T-13 | Path traversal, 인코딩 우회, symlink가 차단되고, 문서가 허용 루트(`private/`, `public/`, `.archive/`) 밖에 쓰이지 않는다. | SEC-05, DOC-01, DOC-02 | EV-08 |
| T-14 | (변경) Next.js의 Markdown 렌더링 결과에서 `<script>`·이벤트 속성·`javascript:` URL이 제거되고, 제목·Tag·사용자명 출력이 escape된다. 내 문서 화면, 공개 문서, 편집 미리보기에서 모두 확인한다. | SEC-05, ARC-09 | EV-08 |
| T-15 | YAML Alias, 1 MiB 초과 입력이 거부된다. | DOC-06 | EV-08 |
| T-16 | Git 명령 셸 실행 금지, 인자 주입, 커밋 메시지 줄바꿈, 관리 경로 외 stage, 타임아웃이 방어된다. | OPS-03 | EV-08 |
| T-17 | 제목·요약·유형·Tag 검증, Tag 정규화, UTC ISO-8601 시각 형식이 DTO와 Front Matter 재파싱 모두에서 동작한다. | DOC-04, DOC-05, DOC-07 | EV-08 |

### 4.4 정합성 및 복구

| ID | 검증 내용 | 요구사항 | 증거 |
|---|---|---|---|
| T-18 | (변경) 파일 확정 후 DB 실패 시 원본이 보존되고, 응답이 `index_dirty`로 구분되며, ERROR log에 `INDEX_DIRTY`가 남는다([TKIK001-D026](../../records/07.decision/TKIK001-D026.md)). | STO-01, STO-02, OPS-07 | EV-03 |
| T-19 | (변경) Git commit 실패가 저장 성공으로 가려지지 않고(ERROR log `GIT_DIRTY`), 미커밋 변경 수와 복구 절차(남은 변경 commit)가 관리 상태 API에 보인다. push는 없다([TKIK001-D027](../../records/07.decision/TKIK001-D027.md)). | STO-02, OPS-07 | EV-03 |
| T-20 | (변경) 공개 범위 변경(`private` ↔ `public`)에서 DB 갱신과 원복이 모두 실패하면 `RECONCILE_REQUIRED`가 된다. | STO-04 | EV-03 |
| T-21 | 보관에서 DB 실패 시 파일이 원위치로 복원되고, 복원도 실패하면 운영 장애로 기록된다. | STO-05 | EV-03 |
| T-22 | 같은 문서의 동시 수정에서 버전 충돌이 검출된다. | STO-07 | EV-03 |
| T-23 | Re-index 중에는 앱의 파일 변경이 차단되고, 사전 검증이 실패하면 기존 문서 인덱스가 유지된다. | STO-08, IDX-01, IDX-03, IDX-05 | EV-04 |
| T-24 | (변경) DB에만 있고 파일이 없는 문서는 Re-index가 색인에서 지우고 보고서에 남긴다([TKIK001-D029](../../records/07.decision/TKIK001-D029.md)). | IDX-06 | EV-04 |
| T-25 | (변경) Re-index가 소유자·scope를 복구하고 값 표기를 변환하며, 소유자 계정을 바꾸지 않는다. `owner_id`가 소유자와 다르거나 `scope: team`인 파일은 사전 검증 실패가 된다. | IDX-03, IDX-04, IDX-05, DOC-08, DATA-05 | EV-04 |
| T-26 | `ACTIVE` ADMIN이 없는 비어 있지 않은 계정 DB에서 일반 기동은 승격하지 않고, 오프라인 복구 경로만 동작한다. | AUTH-05 | EV-02 |
| T-27 | (해당 없음) 계정 DB 백업을 두지 않는다([TKIK001-D029](../../records/07.decision/TKIK001-D029.md)). 빈 사용자 테이블에서 bootstrap으로 소유자가 다시 만들어지는 것은 T-06이 확인한다. | — | — |
| T-28 | 보관된 문서가 목록·검색·Tag·Re-index·공개 API에서 제외된다. | STO-06, IDX-02 | EV-04 |

### 4.5 운영·성능·검색

| ID | 검증 내용 | 요구사항 | 증거 |
|---|---|---|---|
| T-29 | 고정 검색 데이터셋 20쿼리의 Top-5 포함률을 측정한다. 본문에만 있는 단어로는 검색되지 않음을 확인한다. | SRCH-03, SRCH-04 | EV-07 |
| T-30 | §5의 성능 목표를 측정한다. | §5 | EV-09 |
| T-31 | (변경) 등록하지 않은 IP에서 전용 포트 접근이 nginx에서 403으로 차단된다. 등록 IP에서도 Next.js·Spring Boot·MySQL 포트에는 직접 접근할 수 없다(`127.0.0.1` 바인딩, [TKIK001-D031](../../records/07.decision/TKIK001-D031.md)). 재부팅 후 서비스가 자동 기동된다. | SEC-01, OPS-01 | EV-05 |
| T-32 | 새 서버에서 원격 Git clone 후 Re-index로 복원된다. | OPS-05 | EV-06 |
| T-33 | (변경) 앱/DB 재기동 시 Spring Boot가 DB 준비를 기다리고, Next.js가 API 준비 전 실패를 성공으로 가장하지 않는다. | OPS-02, OPS-05 | EV-05 |
| T-34 | (해당 없음) 원격 Push·백업 Timer가 없다([TKIK001-D027](../../records/07.decision/TKIK001-D027.md)). 앱 안 commit 직렬화는 `DocumentHistory`가 한다. | — | — |
| T-35 | (추가) Next.js가 `/api/*`를 Spring Boot로 전달하고, 같은 주소에서 세션 쿠키와 CSRF 헤더가 동작한다. 신뢰하지 않는 `Forwarded` 헤더를 무시한다. nginx는 앱이 쓰는 전달 헤더(`X-Forwarded-For`·`X-Forwarded-Proto`·`X-Real-IP`)를 접속 정보로 다시 쓰고, 위험한 전달 헤더 8개(`X-Forwarded-Host`·`X-Forwarded-Port`·`Forwarded`·`X-Forwarded-Prefix`·`X-Forwarded-Server`·`X-Forwarded-Ssl`·`X-Original-URL`·`x-middleware-subrequest`)는 비운다(TKIK001-D031 정정). | ARC-08, SEC-03, SEC-04 | EV-01 |

## 5. 성능 및 사용 측정 방법

환경과 데이터셋을 증거(EV-09)에 기록한다. 기준값은 활성 문서 1,000건 이하, 사용자(소유자) 1명 기준이다(ASM-01). 성능은 완료 기준이 아닌 측정 기록이다.

| 작업 | 목표 | 측정 조건 | 테스트 |
|---|---:|---|---|
| 목록/상세 | p50 ≤ 500 ms | Git 작업 시간 제외, 30회 이상 반복, Next.js 경유 | T-30 |
| 검색/Tag 필터 | p50 ≤ 1,000 ms | 권한 필터 포함 | T-30 |
| 저장 | p50 ≤ 1,000 ms | 파일 확정 및 DB 반영, Git commit 시간 별도 | T-30 |
| 검색 품질 | Top-5 ≥ 80% | 고정 20쿼리에서 최소 16쿼리 성공 | T-29 (DONE-05) |
| Re-index 정합성 | UUID/소유자/scope 100% | Markdown 전체 스캔 후 DB 대조 | T-25 (DONE-06) |

## 6. 제품 KPI

KPI는 기능 테스트를 대체하지 않는다. 실제 사용량이 적다는 이유로 권한·복구 테스트를 생략하지 않는다.

| ID | KPI | 측정 정의 | 목표 | 연결된 완료 기준 |
|---|---|---|---:|---|
| K-01 | (변경) 로그인 경계 | 소유자가 아닌 계정의 로그인 거부 비율 | 100% | DONE-04 (T-02) |
| K-02 | (삭제) 승인 처리 시간 — 승인 흐름 없음(D006) | — | — | — |
| K-03 | (변경) 공개 | 공개한 문서가 로그인 없는 브라우저에서 읽힘 | 공개 ≥ 1건 | DONE-03 |
| K-04 | 실제 사용 | 사용 기간 중 문서 누적량 및 사용일 | 문서 ≥ 20건, 5영업일 | DONE-03 |
| K-05 | (삭제) 팀 공유 가치 — 팀·Synthesis 없음(D006) | — | — | — |
| K-06 | (변경) 비공개 유출 | 비로그인 요청의 비공개 문서 접근·노출 | 0건 | DONE-02, DONE-04 |
| K-07 | (변경) 복구 가능성 | 문서 Re-index 및 계정 DB 복원 | UUID/owner/scope 100%, 계정·역할 복원 | DONE-06, DONE-07 |
| K-08 | 운영 백업 | 계정 DB 백업 성공 및 복원 훈련 | 변경 후/일일 백업 확인, 복원 성공 | DONE-06, DONE-08 |
| K-09 | 결함 | 릴리스 시 Critical/High 결함 | 0건 | DONE-04 |

사용 일정은 Master의 날짜 기준(ASM-03)을 따른다.

## 7. 운영 기술 기준

- 외부 전용 포트는 nginx(`docker/nginx/nginx.conf`)만 받고 Next.js 화면 서버로 넘긴다. Next.js·Spring Boot·MySQL은 `127.0.0.1`에만 바인딩한다(SEC-01, ARC-08, [TKIK001-D031](../../records/07.decision/TKIK001-D031.md)).
- nginx: IP 허용 목록은 `allow`/`deny all`(저장소 밖 `config/nginx/allow.conf`를 `include`, 파일이 없으면 기동하지 않음). 로그인 시작·callback에 `limit_req`(키 `$binary_remote_addr`, `rate=20r/m`, `burst=5 nodelay`, 429). `client_max_body_size 2m`, `server_tokens off`, `proxy_buffering off`(Next.js streaming). 앱 로그와 nginx 접근 로그에는 쿼리 문자열(검색어)을 남기지 않는다. nginx 오류 로그에는 오류가 난 요청의 요청 줄(쿼리 포함)이 남는다(rate limit 초과, 502·504 등).(TKIK001-D025·D031 정정, OPS-07)
- nginx는 앱이 쓰는 전달 헤더(`X-Forwarded-For`, `X-Forwarded-Proto`, `X-Real-IP`)를 접속 정보로 다시 쓰고, 위험한 전달 헤더(`X-Forwarded-Host`, `X-Forwarded-Port`, `Forwarded`, `X-Forwarded-Prefix`, `X-Forwarded-Server`, `X-Forwarded-Ssl`, `X-Original-URL`, `x-middleware-subrequest`)는 비운다. 그 밖의 헤더는 그대로 넘어간다. `Host`는 클라이언트 값 그대로다. Next.js는 `/api/*` 요청을 Spring Boot로 넘긴다. Spring Boot는 전달 헤더를 믿지 않는다(`forward-headers-strategy: none`, OAuth 주소는 `APP_BASE_URL` 고정, SEC-04, T-35).
- 앱 필터(로그인 rate limit, 본문 크기)는 원문 URI가 아니라 디코딩·정규화된 경로(`servletPath + pathInfo`)로 비교한다(독립 AI 검토 #21 W-1).
- OAuth callback은 실제 배포 주소(DuckDNS 도메인 + 전용 포트, HTTP)와 일치시킨다. 도메인·포트는 설정값으로 둔다(AUTH-08, SEC-04, TKIK001-D003·D004).
- 세션 쿠키는 `HttpOnly`, `SameSite`를 적용한다. `Secure`는 설정값으로 두고, HTTP 운영 중에는 끄고 HTTPS를 적용할 때(2027년 목표) 켠다(SEC-03, TKIK001-D004). CSRF는 세션 쿠키 + CSRF 헤더 방식이다(TKIK001-D007).
- CSP는 Next.js가 `next.config.ts`의 `headers()`로 모든 화면에 낸다([TKIK001-D030](../../records/07.decision/TKIK001-D030.md)): `default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data: https:; connect-src 'self'; font-src 'self'; object-src 'none'; frame-ancestors 'none'; base-uri 'self'; form-action 'self' https://github.com`. nonce 방식은 쓰지 않는다(정적 화면 캐시 유지). 외부 https 이미지는 허용한다(TKIK001-D021 미해결 질문 1). `X-Content-Type-Options: nosniff`, `Referrer-Policy: same-origin`도 낸다.
- 컨테이너는 Docker Compose로 실행하고, 컨테이너 안의 앱은 root가 아닌 사용자로 실행한다([TKIK001-D009](../../records/07.decision/TKIK001-D009.md)). DB 준비 확인은 Compose의 `healthcheck`와 `depends_on: condition: service_healthy`로 하되, 앱의 DB 연결 재시도는 따로 구현한다(OPS-01, OPS-02). 백업 Timer 방식은 D009 미해결 질문 4다.
- Git은 서버 안의 변경 이력이다. 원격·Push·공용 잠금 파일은 없다([TKIK001-D027](../../records/07.decision/TKIK001-D027.md)). 앱이 `git` 명령으로 저장마다 commit한다([TKIK001-D028](../../records/07.decision/TKIK001-D028.md)).
- 관리 상태에는 마지막 성공 Push, 실패 사유, `GIT_DIRTY`, `INDEX_DIRTY`, `RECONCILE_REQUIRED`, Re-index 불일치 보고서를 표시한다. 비공개 문서 제목이나 본문을 일반 운영 로그에 남기지 않는다(OPS-07).

## 8. 관련 문서

- [v0.9.1 Master](./ai-thinking-archive-v0.9.1-master.md)
- [v0.9.1 Product & Architecture](./ai-thinking-archive-v0.9.1-spec.md)
- [v0.9.1 Implementation & Operations](./ai-thinking-archive-v0.9.1-impl-ops.md)
- [v0.9.1 Executive Summary](./ai-thinking-archive-v0.9.1-summary.md)
