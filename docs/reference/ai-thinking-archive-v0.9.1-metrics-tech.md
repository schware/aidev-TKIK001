---
title: "AI Thinking Archive v0.9.1 - Technical Specification & KPI"
status: draft
version: "0.9.1"
based_on: "0.9.0"
created_at: "2026-12-01"
drafted_by: mixed
description: "사용자 승인, 개인/팀 권한, 검색 인덱스, 테스트 카탈로그 및 사내 파일럿 KPI 기술 기준"
---

# AI Thinking Archive v0.9.1 - Technical Specification & KPI

> 본 문서는 [v0.9.1 Master](./ai-thinking-archive-v0.9.1-master.md)의 기술·측정 파생 문서다. 요구사항은 Master에서만 정의한다. 이 문서는 DDL, 값 표기 대응, 테스트 카탈로그(T), 성능 목표, KPI(K)의 원본이다. 충돌 시 Master를 우선한다.

## 1. 기술 스택 및 실행 형태

- Java 21, Spring Boot 3.4.x, Spring Security, OAuth2 Client (GitHub) — Spring Boot 버전은 미결(OPEN-04)
- MySQL 8.4, Spring Data JPA, Flyway (DATA-04)
- CommonMark HTML renderer 및 SnakeYAML Safe Loader (DOC-06, SEC-05)
- Thymeleaf와 Vanilla JavaScript — React + TypeScript SPA로 바꾸기로 결정했다([TKIK001-D001](../../records/07.decision/TKIK001-D001.md), `decided`, OPEN-09). D001의 미해결 질문을 정한 뒤 이 줄과 D001의 “영향”에 적은 항목을 함께 고친다.
- Rootless Podman, systemd User Service/Timer, Linux Native `git` 및 `flock` (OPS-01, STO-09) — 개발·테스트 환경은 미결(OPEN-06)
- 단일 애플리케이션 인스턴스, 내부 접속 경로 뒤에서 운용 (ARC-07, SEC-01)
- 외부 AI API 호출·문서 전송 없음 (SRCH-05)

## 2. 저장 모델 및 DDL 기준

다음 DDL은 논리 기준이다. 환경별 SQL 타입·인덱스·migration은 실제 MySQL 8.4에서 검증하고 Flyway로 적용한다(DATA-04). 모든 시간은 앱에서 UTC로 기록한다(DOC-07).

### 2.1 사용자 및 가입 상태

요구사항: DATA-01, AUTH-01~05

```sql
CREATE TABLE users (
    github_id BIGINT NOT NULL PRIMARY KEY,
    login VARCHAR(100) NULL,
    role VARCHAR(16) NOT NULL DEFAULT 'MEMBER',
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    registered_at DATETIME(6) NULL,
    reviewed_by BIGINT NULL,
    reviewed_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT chk_users_role CHECK (role IN ('MEMBER', 'ADMIN')),
    CONSTRAINT chk_users_status CHECK (
        status IN ('PENDING', 'ACTIVE', 'REJECTED', 'DISABLED')
    ),
    CONSTRAINT fk_users_reviewer FOREIGN KEY (reviewed_by)
        REFERENCES users(github_id) ON DELETE RESTRICT,
    INDEX idx_users_status_registered (status, registered_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

- 사용자 테이블이 비어 있는 최초 설치에서 `BOOTSTRAP_ADMIN_GITHUB_ID` 사용자만 `ADMIN/ACTIVE`로 생성한다. 이 설정은 기존 사용자의 상태/역할을 매 시작마다 덮어쓰지 않는다(AUTH-05).
- 사용자 행은 있지만 활성 ADMIN이 없는 복구는 기동 시 자동 처리하지 않는다. 제한된 오프라인 복구 명령만 사용한다(AUTH-05, [Impl-Ops §7](./ai-thinking-archive-v0.9.1-impl-ops.md#사용자-승인역할-db-유실)).
- OAuth 신규 가입은 `MEMBER/PENDING`이다. 승인·거부·비활성화는 ADMIN 서버 측 권한 검사와 CSRF 검증을 통과해야 한다(AUTH-02, AUTH-03).
- 계정 삭제 대신 상태를 비활성화한다. 기존 세션도 요청마다 계정 상태를 재검증한다(AUTH-04).
- GitHub 로그인명은 바뀔 수 있으므로 권한 키로 쓰지 않는다(AUTH-01). Re-index placeholder의 `login`과 가입 시각은 NULL일 수 있으며, 해당 ID가 OAuth 로그인하면 표시 정보를 보완하되 `PENDING`은 유지한다(IDX-04). 불필요한 이메일은 수집하지 않는다.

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
    CONSTRAINT chk_documents_scope CHECK (scope IN ('PRIVATE', 'TEAM')),
    CONSTRAINT chk_documents_type CHECK (type IN ('THOUGHT', 'DESIGN', 'DECISION')),
    CONSTRAINT fk_documents_owner FOREIGN KEY (owner_github_id)
        REFERENCES users(github_id) ON DELETE RESTRICT,
    INDEX idx_owner_scope_updated (owner_github_id, scope, updated_at DESC),
    INDEX idx_scope_updated (scope, updated_at DESC),
    FULLTEXT INDEX idx_ft_search (title, summary, keywords) WITH PARSER ngram
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

- 본문은 DB에 저장하지 않는다. 문서 UUID와 상대 파일 경로는 서버가 관리한다(DATA-02, DOC-02).
- `version`은 낙관적 버전 검사에 쓴다(STO-07).
- 소유자 row가 없으면 Re-index가 `PENDING` placeholder를 만들 수 있으나 `ACTIVE`나 `ADMIN`으로 승격하지 않는다(IDX-04). `fk_documents_owner` 때문에 placeholder가 먼저 있어야 한다.
- 제목 1~200자, 요약 최대 1,000자, 본문 포함 파일 최대 1 MiB를 서버 입력 검증과 Re-index 모두에서 강제한다(DOC-04, DOC-06).
- 모든 사용자 제공 SQL 값은 파라미터 바인딩한다. 권한 조건은 쿼리 단계에서 적용한다(SRCH-01).

### 2.3 감사 이벤트

요구사항: DATA-03, AUTH-03, STO-03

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
| `USER_SIGNED_UP` | AUTH-02 |
| `USER_APPROVED`, `USER_REJECTED`, `USER_DISABLED` | AUTH-03 |
| `DOCUMENT_CREATED`, `DOCUMENT_UPDATED` | STO-01 (유형 변경 포함, STO-04) |
| `DOCUMENT_SHARED`, `DOCUMENT_UNSHARED` | STO-03 |
| `DOCUMENT_ARCHIVED` | STO-05 |

- ADMIN 역할 변경과 bootstrap 오프라인 복구는 앱 기능이 아니므로 감사 이벤트가 아니라 운영 기록에 남긴다(AUTH-05).
- 문서 본문, 비밀값, 불필요한 검색어는 감사 이벤트에 넣지 않는다.
- 애플리케이션은 일반 사용자의 이벤트 수정·삭제를 제공하지 않는다. 이는 법적·변조 방지 감사 시스템을 의미하지 않는다.

### 2.4 파일과 DB의 값 표기 대응 (DOC-08)

| 항목 | 파일 (Front Matter) | DB |
|---|---|---|
| 공유 범위 | `private`, `team` | `PRIVATE`, `TEAM` |
| 유형 | `thought`, `design`, `decision` | `THOUGHT`, `DESIGN`, `DECISION` |
| 소유자 | `owner_id` (문자열) | `owner_github_id` (BIGINT) |
| Tag | `keywords` (YAML 목록) | `keywords` (쉼표로 감싼 정규화 문자열, §3.2) |

애플리케이션이 저장과 Re-index에서 양방향으로 변환한다. 표에 없는 값은 거부한다(IDX-03).

### 2.5 DB 권한 및 백업

요구사항: OPS-06, DATA-05

- 애플리케이션 DB 계정에는 필요한 SELECT/INSERT/UPDATE/DELETE 권한만 부여한다. 스키마 변경과 사용자 계정 생성은 배포 계정으로 수행한다.
- 문서 인덱스는 Markdown에서 다시 만들 수 있지만 사용자·승인·역할·감사 테이블은 그렇지 않다(ARC-02).
- 승인/역할 변경 후와 최소 하루 한 번, 해당 DB를 별도 위치에 암호화 백업한다. 백업 위치·접근권한·보존 기간은 미결이다(OPEN-05).
- 백업 복원 후 사용자 상태를 검증하기 전에는 일반 사용자의 로그인을 활성화하지 않는다. Git 원격에는 권한 DB 백업을 올리지 않는다.

## 3. 권한을 적용한 검색 전략

### 3.1 개인·팀 필터

요구사항: SRCH-01, AUTHZ-01~03

- 활성 사용자의 개인 문서: `owner_github_id = :currentUserId AND scope = 'PRIVATE'`
- 팀 문서: `scope = 'TEAM'`
- 모든 문서 조회·목록·검색·Tag 집계·Synthesis 선택에서 계정 상태 `ACTIVE`를 먼저 검증한다(AUTH-04, AUTHZ-02).
- ADMIN은 `PENDING` 사용자 관리 권한을 가지지만 다른 사용자의 개인 문서 권한을 얻지 않는다(AUTHZ-03).

### 3.2 Tag 및 통합 검색

요구사항: SRCH-02~04, DOC-05

- Tag 저장 값은 쉼표로 감싼 정규화 문자열을 사용한다. Exact Match 예: `keywords LIKE CONCAT('%,', :tag, ',%')`. DOC-05가 `%`, `_`, `,`를 거부하므로 LIKE 와일드카드가 섞이지 않는다.
- Full-text: `MATCH(title, summary, keywords) AGAINST(:query IN BOOLEAN MODE)`와 권한·scope 조건을 함께 적용한다.
- MySQL ngram 설정과 인덱스는 신규 설치뿐 아니라 기존 데이터 migration에서도 검증한다.
- 고정 검색 데이터셋은 20개 쿼리와 쿼리별 기대 문서 ID 하나를 포함한다. Top-5 결과 안에 기대 문서가 있는 쿼리 비율을 계산한다. 목표 80%는 최소 16/20 성공이다(SRCH-04, T-29).
- 데이터셋 파일은 `docs/evidence/search-cases-v0.9.csv`로 관리한다. 아직 마련되지 않았다면 검색 성능 주장을 완료로 표시하지 않는다.

## 4. 테스트 카탈로그

이 표가 테스트의 원본이다. 각 테스트는 검증하는 요구사항 ID와 결과를 담는 증거([Impl-Ops §8](./ai-thinking-archive-v0.9.1-impl-ops.md#8-테스트-증거-및-릴리스-판정))를 적는다.

### 4.1 가입 및 권한

| ID | 검증 내용 | 요구사항 | 증거 |
|---|---|---|---|
| T-01 | 비인증 요청이 모든 문서·검색·관리 경로에서 차단된다. | AUTHZ-02 | EV-01 |
| T-02 | 새 OAuth 계정이 반드시 `MEMBER/PENDING`으로 생성되고 `USER_SIGNED_UP`이 남는다. | AUTH-01, AUTH-02 | EV-01, EV-02 |
| T-03 | `PENDING`, `REJECTED`, `DISABLED`와 만료 전 기존 세션이 문서·검색·Tag·Synthesis에 접근하지 못한다. 비활성화된 사용자의 문서는 남는다. | AUTH-02, AUTH-04, AUTH-07 | EV-01, EV-02 |
| T-04 | ADMIN만 가입 승인·거부·비활성화를 할 수 있고 감사 이벤트가 남는다. | AUTH-03 | EV-01, EV-02 |
| T-05 | CSRF 토큰 없는 변경 요청이 거부된다. 배포 도메인과 다른 OAuth callback·허용되지 않은 리디렉션이 거부된다. | SEC-03, SEC-04, AUTH-08 | EV-01 |
| T-06 | bootstrap ADMIN만 생성되고, 첫 가입자나 요청 파라미터가 관리자 권한을 얻지 못한다. bootstrap 설정이 기존 사용자의 상태/역할을 덮어쓰지 않는다. | AUTH-05 | EV-02 |
| T-07 | 가입 대기 계정이 사용자 목록과 다른 계정의 존재 여부를 조회하지 못한다. | SEC-02 | EV-01 |
| T-08 | 로그인/가입 endpoint에 rate limit이 적용된다. | SEC-02, AUTH-06 | EV-01 |

### 4.2 문서 격리

| ID | 검증 내용 | 요구사항 | 증거 |
|---|---|---|---|
| T-09 | 타 사용자 개인 문서 UUID 직접 조회·수정·보관이 MEMBER와 ADMIN 모두에게 거부된다. | AUTHZ-01, AUTHZ-02, AUTHZ-03, ARC-04 | EV-01 |
| T-10 | 목록·검색·Tag 개수·Synthesis 대상에서 개인 문서의 존재나 메타데이터가 새지 않는다. | AUTHZ-02, ARC-03, SRCH-01, SRCH-02, SRCH-05 | EV-01 |
| T-11 | 팀 문서의 작성자 권한과 ADMIN 권한(수정·공유 해제·보관) 경계가 행렬과 일치한다. | AUTHZ-01, STO-03 | EV-01 |
| T-12 | 개인→팀 공유는 소유자만 가능하고, 확인 동작을 거치며, 서버가 Front Matter를 다시 만들고 `DOCUMENT_SHARED`를 남긴다. | STO-03, DOC-03, ARC-05 | EV-01 |

### 4.3 입력 방어

| ID | 검증 내용 | 요구사항 | 증거 |
|---|---|---|---|
| T-13 | Path traversal, 인코딩 우회, symlink가 차단되고, 문서가 허용 루트(`private/`, `team/`, `.archive/`) 밖에 쓰이지 않는다. | SEC-05, DOC-01, DOC-02 | EV-08 |
| T-14 | 사용자명·Tag·제목·본문 출력의 HTML escape, XSS, `javascript:` URL이 차단된다. | SEC-05 | EV-08 |
| T-15 | YAML Alias, 1 MiB 초과 입력이 거부된다. | DOC-06 | EV-08 |
| T-16 | Git 명령 셸 실행 금지, 인자 주입, 커밋 메시지 줄바꿈, 관리 경로 외 stage, 타임아웃이 방어된다. | OPS-03 | EV-08 |
| T-17 | 제목·요약·유형·Tag 검증, Tag 정규화, UTC ISO-8601 시각 형식이 DTO와 Front Matter 재파싱 모두에서 동작한다. | DOC-04, DOC-05, DOC-07 | EV-08 |

### 4.4 정합성 및 복구

| ID | 검증 내용 | 요구사항 | 증거 |
|---|---|---|---|
| T-18 | 파일 확정 후 DB 실패 시 원본이 보존되고 `INDEX_DIRTY`가 표시된다. | STO-01, STO-02, OPS-07 | EV-03 |
| T-19 | Git commit/push 실패가 저장 성공으로 가려지지 않고 `GIT_DIRTY`와 복구 절차가 노출된다. | STO-02, OPS-07 | EV-03 |
| T-20 | 공유 범위 변경에서 DB 갱신과 원복이 모두 실패하면 `RECONCILE_REQUIRED`가 된다. | STO-04 | EV-03 |
| T-21 | 보관에서 DB 실패 시 파일이 원위치로 복원되고, 복원도 실패하면 운영 장애로 기록된다. | STO-05 | EV-03 |
| T-22 | 같은 문서의 동시 수정에서 버전 충돌이 검출된다. | STO-07 | EV-03 |
| T-23 | Re-index 중에는 앱의 파일 변경이 차단되고, 사전 검증이 실패하면 기존 문서 인덱스가 유지된다. | STO-08, IDX-01, IDX-03, IDX-05 | EV-04 |
| T-24 | DB에만 있는 문서가 발견되면 Re-index 교체가 중단되고 이전 인덱스와 불일치 보고서가 남는다. | IDX-06 | EV-04 |
| T-25 | Re-index가 소유자·scope를 복구하고 값 표기를 변환하며, 기존 사용자 상태·역할을 바꾸지 않고 누락 소유자는 `PENDING` placeholder로만 만든다. | IDX-04, IDX-05, DOC-08, DATA-05 | EV-04 |
| T-26 | 활성 ADMIN이 없는 비어 있지 않은 계정 DB에서 일반 기동은 승격하지 않고, 오프라인 복구 경로만 동작한다. | AUTH-05 | EV-02 |
| T-27 | 암호화 권한 DB 백업 복원 후 사용자 승인 상태와 역할이 보존된다. | OPS-06, DATA-05 | EV-02 |
| T-28 | 보관된 문서가 목록·검색·Tag·Re-index에서 제외된다. | STO-06, IDX-02 | EV-04 |

### 4.5 운영·성능·검색

| ID | 검증 내용 | 요구사항 | 증거 |
|---|---|---|---|
| T-29 | 고정 검색 데이터셋 20쿼리의 Top-5 포함률을 측정한다. 본문에만 있는 단어로는 검색되지 않음을 확인한다. | SRCH-03, SRCH-04 | EV-07 |
| T-30 | §5의 성능 목표를 측정한다. | §5 | EV-09 |
| T-31 | 외부에서 앱 포트에 접근할 수 없고, 재부팅 후 서비스가 자동 기동된다. | SEC-01, OPS-01 | EV-05 |
| T-32 | 새 서버에서 원격 Git clone 후 Re-index로 복원된다. | OPS-05 | EV-06 |
| T-33 | 앱/DB 재기동 시 앱이 DB 준비를 기다리고 실패를 성공으로 가장하지 않는다. | OPS-02, OPS-05 | EV-05 |
| T-34 | 백업 Push 실패 후 재시도가 성공하고, 공용 락이 앱 Commit과 백업을 직렬화하며, 실패 사유가 관리 상태에 보인다. | OPS-04, STO-09, OPS-07 | EV-05 |

## 5. 성능 및 파일럿 측정 방법

환경과 데이터셋을 증거(EV-09)에 기록한다. 기준값은 활성 문서 1,000건 이하, 승인 사용자 5~10명인 파일럿 기준이다(ASM-01). 성능은 완료 기준이 아닌 측정 기록이다.

| 작업 | 목표 | 측정 조건 | 테스트 |
|---|---:|---|---|
| 목록/상세 | p50 ≤ 500 ms | Git 작업 시간 제외, 30회 이상 반복 | T-30 |
| 검색/Tag 필터 | p50 ≤ 1,000 ms | 개인·팀 권한 필터 포함 | T-30 |
| 저장 | p50 ≤ 1,000 ms | 파일 확정 및 DB 반영, Git commit 시간 별도 | T-30 |
| 검색 품질 | Top-5 ≥ 80% | 고정 20쿼리에서 최소 16쿼리 성공 | T-29 (DONE-05) |
| Re-index 정합성 | UUID/소유자/scope 100% | Markdown 전체 스캔 후 DB 대조 | T-25 (DONE-06) |

## 6. 제품 KPI

KPI는 기능 테스트를 대체하지 않는다. 실제 사용량이 적다는 이유로 권한·복구 테스트를 생략하지 않는다. “연결된 완료 기준”이 없는 KPI는 참고 지표이며, 완료 기준에 넣을지는 미결이다(OPEN-07).

| ID | KPI | 측정 정의 | 목표 | 연결된 완료 기준 |
|---|---|---|---:|---|
| K-01 | 승인 흐름 | 신규 가입이 `PENDING`에서 시작하고 ADMIN 결정이 감사 이벤트로 남는 비율 | 100% | DONE-04 (T-02, T-04) |
| K-02 | 승인 처리 시간 | `PENDING` 등록부터 승인/거부까지 영업일 기준 p90 | ≤ 1영업일 | 참고 (OPEN-07) |
| K-03 | 파일럿 활성화 | 승인된 사용자 수 및 실제 문서 생성/수정 사용자 | 승인 ≥ 2명, 활동 ≥ 2명 | DONE-03 |
| K-04 | 실제 사용 | 파일럿 기간 중 문서 누적량 및 사용일 | 문서 ≥ 20건, 5영업일 | DONE-03 |
| K-05 | 팀 공유 가치 | 명시적 팀 공유 문서 및 수동 Synthesis | 팀 문서 ≥ 3건, Synthesis ≥ 1건 | 참고 (OPEN-07, OPEN-02) |
| K-06 | 권한 유출 | 개인 문서 비인가 접근·검색 노출 | 0건 | DONE-02, DONE-04 |
| K-07 | 복구 가능성 | 문서 Re-index 및 사용자 권한 DB 복원 | UUID/owner/scope 100%, 승인/역할 복원 | DONE-06, DONE-07 |
| K-08 | 운영 백업 | 계정 DB 백업 성공 및 복원 훈련 | 변경 후/일일 백업 확인, 복원 성공 | DONE-06, DONE-08 |
| K-09 | 결함 | 릴리스 시 Critical/High 결함 | 0건 | DONE-04 |

파일럿 일정은 Master의 날짜 기준(ASM-03)을 따른다.

## 7. 운영 기술 기준

- OAuth callback은 실제 내부 HTTPS 호스트와 일치시킨다. 앱은 localhost에만 바인딩한다(AUTH-08, SEC-01, SEC-04).
- HTTPS 세션 쿠키는 `Secure`, `HttpOnly`, `SameSite`를 적용한다(SEC-03).
- CSP 기본 정책은 `default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:; object-src 'none'; frame-ancestors 'none'; base-uri 'self'; form-action 'self' https://github.com`을 기준으로 검증한다(SEC-03).
- Reverse Proxy가 전달 헤더를 설정하는 경우 신뢰 목록에 등록한 Proxy만 허용한다. 클라이언트가 보낸 임의 `Forwarded` 헤더를 신뢰하지 않는다(SEC-04).
- Rootless Quadlet 및 백업 User Timer는 `archive` 계정에서 실행한다. DB 준비 상태 확인과 앱 재시도는 별도로 구현한다(OPS-01, OPS-02).
- Git 백업은 `/srv/ai-thinking-archive/run/archive-git.lock`을 사용하며 Push 직전에 관리 대상 변경의 commit 여부를 확인한다(STO-09, OPS-04).
- 관리 상태에는 마지막 성공 Push, 실패 사유, `GIT_DIRTY`, `INDEX_DIRTY`, `RECONCILE_REQUIRED`, Re-index 불일치 보고서를 표시한다. 개인 문서 제목이나 본문을 일반 운영 로그에 남기지 않는다(OPS-07).

## 8. 관련 문서

- [v0.9.1 Master](./ai-thinking-archive-v0.9.1-master.md)
- [v0.9.1 Product & Architecture](./ai-thinking-archive-v0.9.1-spec.md)
- [v0.9.1 Implementation & Operations](./ai-thinking-archive-v0.9.1-impl-ops.md)
- [v0.9.1 Executive Summary](./ai-thinking-archive-v0.9.1-summary.md)
