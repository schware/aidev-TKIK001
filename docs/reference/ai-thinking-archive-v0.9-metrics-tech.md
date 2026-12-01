---
title: "AI Thinking Archive v0.9 - Technical Specification & KPI"
status: draft
version: "0.9.0"
created_at: "2026-12-01"
description: "사용자 승인, 개인/팀 권한, 검색 인덱스, 보안 검증 및 사내 파일럿 KPI 기술 기준"
---

# AI Thinking Archive v0.9 - Technical Specification & KPI

> 본 문서는 [v0.9 Master](./ai-thinking-archive-v0.9-master.md)의 기술·측정 파생 문서다. 구현 및 정책 충돌 시 Master를 우선한다.

## 1. 기술 스택 및 실행 형태

- Java 21, Spring Boot 3.4.x, Spring Security, OAuth2 Client (GitHub)
- MySQL 8.4, Spring Data JPA, Flyway
- CommonMark HTML renderer 및 SnakeYAML Safe Loader
- Thymeleaf와 Vanilla JavaScript
- Rootless Podman, systemd User Service/Timer, Linux Native `git` 및 `flock`
- 단일 애플리케이션 인스턴스, 내부 VPN/HTTPS Reverse Proxy 뒤에서 운용
- 외부 AI API 호출·문서 전송 없음

## 2. 저장 모델 및 DDL 기준

다음 DDL은 논리 기준이다. 환경별 SQL 타입·인덱스·migration은 실제 MySQL 8.4에서 검증하고 Flyway로 적용한다. 모든 시간은 앱에서 UTC로 기록한다.

### 2.1 사용자 및 가입 상태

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

- 사용자 테이블이 비어 있는 최초 설치에서 `BOOTSTRAP_ADMIN_GITHUB_ID` 사용자만 `ADMIN/ACTIVE`로 생성한다. 이 설정은 기존 사용자의 상태/역할을 매 시작마다 덮어쓰지 않는다.
- 사용자 행은 있지만 활성 ADMIN이 없는 복구는 기동 시 자동 처리하지 않는다. 서비스 정지 및 DB 스냅샷 후 설정된 bootstrap ID만 처리하는 제한된 오프라인 복구 명령을 사용하고 결과를 운영 기록에 남긴다.
- OAuth 신규 가입은 `MEMBER/PENDING`이다. 승인·거부는 ADMIN 서버 측 권한 검사 및 CSRF 검증을 통과해야 한다.
- 계정 삭제 대신 상태를 비활성화한다. 기존 세션도 요청마다 계정 상태를 재검증한다.
- 사용자의 GitHub 로그인명은 변경될 수 있으므로 권한 키로 사용하지 않는다. Re-index placeholder의 `login`과 가입 시각은 NULL일 수 있으며, 해당 ID가 OAuth 로그인하면 표시 정보를 보완하되 `PENDING` 상태는 유지한다. 불필요한 이메일은 수집하지 않는다.

### 2.2 문서 검색 인덱스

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

- 본문은 DB에 저장하지 않는다. 문서 UUID와 상대 파일 경로는 서버가 관리한다.
- 파일에서 소유자 row가 누락된 경우 Re-index는 `PENDING` 사용자 placeholder를 만들 수 있으나 `ACTIVE`나 `ADMIN`으로 승격하지 않는다.
- 제목 1~200자, 요약 최대 1,000자, 본문 포함 파일 최대 1 MiB를 서버 입력 검증과 Re-index 모두에서 강제한다.
- 모든 사용자 제공 SQL 값은 파라미터 바인딩한다. 권한 조건은 검색 결과를 받은 뒤 필터링하지 않고 쿼리 단계에서 적용한다.

### 2.3 감사 이벤트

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

- 필수 이벤트: `USER_SIGNED_UP`, `USER_APPROVED`, `USER_REJECTED`, `USER_DISABLED`, `DOCUMENT_CREATED`, `DOCUMENT_UPDATED`, `DOCUMENT_SHARED`, `DOCUMENT_ARCHIVED`.
- 문서 본문, 비밀값, 불필요한 검색어는 감사 이벤트에 넣지 않는다.
- 애플리케이션은 일반 사용자의 이벤트 수정·삭제를 제공하지 않는다. 이는 법적·변조 방지 감사 시스템을 의미하지 않는다.

### 2.4 DB 권한 및 백업

- 애플리케이션 DB 계정에는 필요한 SELECT/INSERT/UPDATE/DELETE 권한만 부여한다. 스키마 변경과 사용자 계정 생성은 배포 계정으로 수행한다.
- 문서 인덱스는 Markdown에서 재생성 가능하지만 사용자·승인·역할·감사 테이블은 그렇지 않다.
- 승인/역할 변경 후와 최소 하루 한 번, 해당 DB를 승인된 별도 위치에 암호화 백업한다. 백업 접근권한과 보존 기간은 회사 정책을 따른다.
- 백업 복원 후 사용자 상태를 검증하기 전에는 일반 사용자의 로그인을 활성화하지 않는다. Git 원격에는 권한 DB 백업을 올리지 않는다.

## 3. 권한을 적용한 검색 전략

### 3.1 개인·팀 필터

- 활성 사용자의 개인 문서: `owner_github_id = :currentUserId AND scope = 'PRIVATE'`
- 팀 문서: `scope = 'TEAM'`
- 모든 문서 조회·목록·검색·Tag 집계·Synthesis 선택에서 계정 상태 `ACTIVE`를 먼저 검증한다.
- ADMIN은 `PENDING` 사용자 목록 관리 권한을 가지지만 다른 사용자의 개인 문서 권한을 얻지 않는다.

### 3.2 Tag 및 통합 검색

- Tag 저장 값은 쉼표로 감싼 정규화 문자열을 사용한다. Exact Match 예: `keywords LIKE CONCAT('%,', :tag, ',%')`.
- Full-text: `MATCH(title, summary, keywords) AGAINST(:query IN BOOLEAN MODE)`와 권한·scope 조건을 함께 적용한다.
- MySQL ngram 설정과 인덱스는 신규 설치뿐 아니라 기존 데이터 migration에서도 검증한다.
- 고정 검색 데이터셋은 20개 쿼리와 각 쿼리의 예상 문서 ID 하나를 포함한다. Top-5 결과 안에 예상 문서가 있는 쿼리 비율을 계산한다. 목표 80%는 최소 16/20 성공이다.
- 데이터셋 파일은 `docs/evidence/search-cases-v0.9.csv`로 관리한다. 아직 마련되지 않았다면 검색 성능 주장을 완료로 표시하지 않는다.

## 4. 보안·권한 검증 기준

### 가입 및 권한

- 새 OAuth 계정이 반드시 `PENDING`으로 생성되는지 확인한다.
- `PENDING`, `REJECTED`, `DISABLED`와 만료 전 기존 세션이 문서·검색·Tag·Synthesis에 접근하지 못하는지 확인한다.
- ADMIN만 가입 승인·거부·비활성화를 할 수 있으며 CSRF 없는 변경 요청은 거부한다.
- bootstrap ADMIN이 사용되고 첫 가입자나 요청 파라미터가 관리자 권한을 얻지 못하는지 확인한다.
- 가입 대기 계정이 사용자 목록과 다른 계정의 존재 여부를 조회하지 못하는지 확인한다.

### 문서 격리 및 입력 방어

- 타 사용자 개인 문서 UUID 직접 조회/수정/보관 거부, 팀 문서 작성자 및 ADMIN 권한 검증
- 목록·검색·Tag 개수·Synthesis 대상에서 개인 문서 존재나 메타데이터가 새지 않음
- 개인→팀 공유 시 소유자 검증, 확인 동작, Front Matter 재생성, 감사 이벤트 기록
- 가입 endpoint rate limit, 사용자명·Tag·제목 출력의 HTML escape
- Path traversal, 인코딩 우회, symlink, HTML/XSS, `javascript:` URL, YAML Alias, 1 MiB 초과 입력 차단
- Git 명령 셸 실행 금지, 관리 경로 외 stage 거부, 커밋 메시지 주입 및 타임아웃 검증

### 정합성 및 복구

- 파일 확정 후 DB 실패 시 원본 보존 및 `INDEX_DIRTY` 안내
- Git commit/push 실패를 저장 성공으로 가장하지 않고 `GIT_DIRTY` 및 복구 절차 노출
- Re-index 전체 사전 검증 실패 시 기존 문서 인덱스 유지
- DB에만 있는 문서가 발견되면 Re-index 교체 중단, 이전 인덱스 보존 및 불일치 보고
- Re-index가 소유자·scope를 복구하되 기존 사용자 상태·역할을 변경하지 않음
- 활성 ADMIN이 없는 비어 있지 않은 계정 DB에서 일반 기동은 승격하지 않고, 승인된 오프라인 복구 경로만 동작
- 암호화 권한 DB 백업 복원 후 사용자 승인 상태와 역할 보존 확인

## 5. 성능 및 파일럿 측정 방법

환경과 데이터셋을 증거 문서에 기록한다. 기준값은 활성 문서 1,000건 이하, 승인 사용자 5~10명인 파일럿 기준이다.

| 작업 | 목표 | 측정 조건 |
|---|---:|---|
| 목록/상세 | p50 ≤ 500 ms | Git 작업 시간 제외, 30회 이상 반복 |
| 검색/Tag 필터 | p50 ≤ 1,000 ms | 개인·팀 권한 필터 포함 |
| 저장 | p50 ≤ 1,000 ms | 파일 확정 및 DB 반영, Git commit 시간 별도 |
| 검색 품질 | Top-5 ≥ 80% | 고정 20쿼리에서 최소 16쿼리 성공 |
| Re-index 정합성 | UUID/소유자/scope 100% | 승인된 Markdown 전체 스캔 후 DB 대조 |

## 6. 제품 KPI 및 완료 조건

| KPI | 측정 정의 | v0.9 파일럿 목표 |
|---|---|---:|
| 승인 흐름 | 신규 가입이 `PENDING`에서 시작하며 ADMIN 결정이 감사 이벤트로 남는 비율 | 100% |
| 승인 처리 시간 | PENDING 등록부터 승인/거부까지 영업일 기준 p90 | ≤ 1영업일 (운영 목표) |
| 파일럿 활성화 | 승인된 사용자 수 및 실제 문서 생성/수정 사용자 | 승인 사용자 ≥ 2명, 활동 사용자 ≥ 2명 |
| 실제 사용 | 파일럿 기간 중 문서 누적량 및 사용일 | 문서 ≥ 20건, 5영업일 사용 |
| 팀 공유 가치 | 명시적 팀 공유 문서 및 수동 Synthesis | 팀 문서 ≥ 3건, Synthesis ≥ 1건 |
| 권한 유출 | 개인 문서 비인가 접근·검색 노출 | 0건 |
| 복구 가능성 | 문서 Re-index 및 사용자 권한 DB 복원 | UUID/owner/scope 100%, 승인/역할 상태 복원 |
| 운영 백업 | 계정 DB 백업 성공 및 복원 훈련 | 변경 후/일일 백업 확인, 복원 성공 |
| 결함 | 릴리스 시 Critical/High 결함 | 0건 |

KPI는 기능 테스트를 대체하지 않는다. 특히 실제 사용량이 적다는 이유로 권한·복구 테스트를 생략하지 않는다.
파일럿 일정은 Master의 날짜 기준을 따른다. 현재 계획은 2026년 12월 17~23일 중 5영업일 사용, 12월 29일 제품 완료, 12월 30~31일 포트폴리오 자료 정리다. 포트폴리오 제출은 제품 완료 기준을 대체하지 않는다.

## 7. 운영 기술 기준

- OAuth callback은 실제 내부 HTTPS 호스트와 일치시킨다. 앱은 localhost에만 바인딩한다.
- HTTPS 세션 쿠키는 `Secure`, `HttpOnly`, `SameSite`를 적용하고 Reverse Proxy는 신뢰 목록에 등록한 경우에만 forwarded headers를 전달한다.
- CSP 기본 정책은 `default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:; object-src 'none'; frame-ancestors 'none'; base-uri 'self'; form-action 'self' https://github.com`을 기준으로 검증한다.
- HTTPS Reverse Proxy가 전달 헤더를 설정하는 경우 신뢰 가능한 Proxy만 허용한다. 클라이언트가 보낸 임의 `Forwarded` 헤더를 신뢰하지 않는다.
- Rootless Quadlet 및 백업 User Timer는 `archive` 계정에서 실행한다. DB 준비 상태 확인과 앱 재시도는 별도로 구현한다.
- Git 백업은 `/srv/ai-thinking-archive/run/archive-git.lock`을 사용하며 Push 직전에 관리 대상 변경의 commit 여부를 확인한다.
- 관리 상태에는 마지막 성공 Push, 실패 사유, 미커밋 변경, Re-index/문서 인덱스 불일치를 표시한다. 개인 문서 제목이나 본문을 일반 운영 로그에 남기지 않는다.

## 8. 관련 기준

- [v0.9 Master](./ai-thinking-archive-v0.9-master.md)
- [v0.9 Product & Architecture](./ai-thinking-archive-v0.9-spec.md)
- [v0.9 Implementation & Operations](./ai-thinking-archive-v0.9-impl-ops.md)
- [v0.9 Executive Summary](./ai-thinking-archive-v0.9-summary.md)
