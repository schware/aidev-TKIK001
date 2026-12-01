---
title: "AI Thinking Archive v0.9 - Product & Architecture Specification"
status: draft
version: "0.9.0"
created_at: "2026-12-01"
description: "개인 문서와 명시적 팀 공유, 관리자 가입 승인을 정의하는 v0.9 제품·아키텍처 명세"
---

# AI Thinking Archive v0.9 - Product & Architecture Specification

> 본 문서는 [v0.9 Master](./ai-thinking-archive-v0.9-master.md)의 파생 명세다. 충돌 시 Master를 우선하며, 구현 전 사내 정책 승인이 필요하다.

## 1. 제품 정의

AI 대화와 개인 지식을 Markdown 원본 및 Git 이력으로 보존하고, 사용자가 선택한 문서만 팀에 공유하는 단일 팀용 내부 파일럿이다.

- 개인 공간과 팀 공간을 같은 앱에서 제공한다.
- 신규 계정은 GitHub OAuth로 가입할 수 있지만 ADMIN 승인 전까지 서비스를 이용할 수 없다.
- 승인된 사용자의 새 문서는 개인 공간에 생성된다. 팀 공유는 문서 소유자가 명시적으로 실행한다.
- 외부 AI를 통한 정리·Synthesis는 사용자 주도다. 앱은 문서를 외부 AI로 전송하지 않는다.
- 목표 사용 규모는 승인된 사용자 5~10명, 단일 팀, 단일 앱 인스턴스다.

## 2. 사용자 및 권한

### 2.1 사용자 상태

```text
GitHub OAuth 최초 로그인
          │
          ▼
       PENDING ── ADMIN 승인 ──▶ ACTIVE (MEMBER)
          │                          │
          └── ADMIN 거부 ──▶ REJECTED│
                                     └── ADMIN 비활성화 ──▶ DISABLED
```

- 신규 OAuth 사용자는 안정된 GitHub 숫자형 ID로 등록하고 `PENDING` 상태로 둔다.
- `PENDING`, `REJECTED`, `DISABLED` 사용자는 문서 데이터에 접근할 수 없다. `PENDING`은 대기 안내와 로그아웃만 가능하다.
- ADMIN은 대기 계정의 신원을 확인하고 승인·거부 또는 기존 계정 비활성화를 수행한다. 승인·거부는 감사 이벤트로 기록한다.
- 최초 ADMIN은 `BOOTSTRAP_ADMIN_GITHUB_ID`로 구성한다. 하드코딩된 기본 비밀번호와 첫 가입자 자동 승격은 금지한다.
- 사용자 테이블이 비어 있지 않지만 활성 ADMIN이 없는 복구 상황은 자동 승격으로 해결하지 않는다. 서비스 정지와 DB 스냅샷 후 설정된 bootstrap ID만 처리하는 제한된 오프라인 복구 절차를 사용하고, 작업 내역을 운영 기록에 남긴다.
- GitHub OAuth는 회사 구성원 여부를 증명하지 않는다. 가입은 사내 네트워크 경계로 제한하고, 소속 확인은 ADMIN의 책임이다.

### 2.2 접근 행렬

| 리소스/기능 | ACTIVE MEMBER | ADMIN |
|---|---|---|
| 본인 개인 문서 | 조회·검색·수정·보관 | 본인 문서에 동일 적용 |
| 타인 개인 문서 | 접근 거부 | 기본 접근 거부 |
| 팀 문서 | 조회·검색, 본인 작성 문서 수정/보관 | 조회·검색·수정·보관 |
| 개인→팀 공유 | 소유자만 | 본인 문서에 한해 |
| 가입 대기 사용자 목록/승인 | 접근 거부 | 조회·승인·거부 |
| Re-index 및 시스템 운영 | 접근 거부 | 허용 |
| ADMIN 권한 변경 | 접근 거부 | 별도 승인된 운영 절차만 |

권한은 화면 노출 여부가 아니라 모든 서버 측 요청에서 확인한다. UUID를 알고 있어도 권한이 생기지 않는다. ADMIN 권한은 개인 문서를 자동으로 열람할 수 있는 권한이 아니다.

## 3. 문서 접근과 공유 흐름

### 3.1 생성

1. 인증된 `ACTIVE` 사용자가 내용을 입력한다.
2. 서버가 `uuid`, `owner_id`, `scope=private`, 생성·갱신 시각을 설정한다.
3. Front Matter를 안전하게 파싱·검증하고 Markdown 원본을 확정한다.
4. 문서 검색 인덱스와 감사 이벤트를 저장한다.
5. Git 커밋 결과를 저장 결과와 별도로 보고한다.

### 3.2 팀 공유

1. 개인 문서 소유자가 명시적 공유 동작을 선택하고 확인한다.
2. 서버가 소유권·활성 계정·문서 버전을 다시 확인한다.
3. 파일을 `private/{githubId}/`에서 `team/`으로 이동하고 Front Matter `scope`를 `team`으로 갱신한다.
4. DB 인덱스를 갱신하고 공유 행위자를 감사 이벤트로 기록한다.
5. 이동이나 DB 반영이 실패하면 원복을 시도한다. 원복도 실패하면 `RECONCILE_REQUIRED`를 운영자에게 노출한다.

팀 공유는 문서가 팀 활성 사용자에게 열람 가능해짐을 의미한다. 앱 관리자는 파일·DB·Git 운영 권한으로 문서에 접근할 수 있으므로 사용자에게 이를 분명히 고지한다.

### 3.3 보관과 영구 삭제

- 보관은 활성 공간에서 `.archive/`로 파일을 이동하고 검색 인덱스에서 제거하는 논리적 삭제다.
- 보관은 Git 이력의 내용까지 지우지 않는다. 영구 삭제나 규제 데이터 보존 보장은 v0.9 범위가 아니다.
- 영구 삭제 의무가 있는 회사 데이터는 회사 정책과 별도 삭제 절차가 확정되기 전까지 저장하지 않는다.

## 4. 원본과 Front Matter

### 경로

```text
contents/
├── private/{githubId}/{yyyyMMdd}-{uuid}.md
├── team/{yyyyMMdd}-{uuid}.md
└── .archive/                 # 비활성화, Re-index 제외
```

### 문서 메타데이터 예시

```yaml
---
uuid: 90d0f8c5-a3d5-4eec-94f9-c15a42f84c17
title: "Example decision"
type: decision
scope: private
owner_id: "12345678"
summary: "검색에 사용할 핵심 내용"
keywords:
  - markdown
  - architecture
created_at: "2026-12-01T10:00:00Z"
updated_at: "2026-12-01T10:00:00Z"
---
```

- 파일명은 전체 UUID를 포함해 불변으로 유지한다. 유형·공유 범위가 바뀌면 파일은 이동하되 UUID와 URL은 유지한다.
- `uuid`, `scope`, `owner_id`, `created_at`은 서버 소유 값이며 클라이언트가 보낸 값을 신뢰하지 않는다.
- 허용 유형은 `thought`, `design`, `decision`이다.
- 제목은 1~200자, 요약은 최대 1,000자다. 필수 문자열은 빈 값과 제어문자를 거부한다.
- Tag는 최대 6개, 개당 50자이며 한글·영문 소문자·숫자·하이픈만 허용한다. 쉼표, `%`, `_`, `/`는 거부한다.
- 모든 시각은 UTC ISO-8601이다. Front Matter와 본문을 포함한 입력 크기는 1 MiB 이하로 제한한다.

## 5. 저장 및 복구 원칙

- Markdown 파일은 문서의 Source of Truth이며, MySQL의 문서 검색 인덱스는 재생성 가능하다.
- 사용자 등록 상태, 승인·거부, 역할 및 감사 이력은 MySQL의 권한 데이터이며 파일에서 복구할 수 없다. 별도 암호화 DB 백업이 필요하다.
- 신규 문서 파일 확정 후 인덱스 반영이 실패하면 파일을 지우지 않는다. UI에 파일은 저장됐으나 검색 인덱스가 갱신되지 않았음을 표시한다.
- Git 커밋 실패는 원문 저장 성공으로 숨기지 않는다. “저장 완료, Git 백업 미완료” 상태와 복구 안내를 제공한다.
- Re-index는 전체 파일 사전 검증과 DB 대조 후 문서 인덱스만 교체한다. DB에만 있는 문서 등 불일치가 있으면 교체를 중단하고 이전 인덱스를 유지한다. 기존 사용자의 승인/역할을 바꾸지 않는다. 소유자 계정이 없으면 로그인명이 없는 `PENDING` placeholder만 만든다. 해당 사용자가 로그인하면 ID를 매칭하고 계속 `PENDING`으로 둔다.
- 앱은 단일 인스턴스로 운영한다. 같은 문서의 동시 수정, Re-index와 파일 변경, 앱 Commit과 백업 Push를 각각 잠금으로 보호한다.

## 6. 회사 사용의 신뢰·보안 경계

- 서비스는 사내 VPN 또는 HTTPS Reverse Proxy 뒤에서만 제공하고 앱 포트 자체를 외부에 공개하지 않는다.
- GitHub OAuth만으로 회사 소속을 보증하지 않는다. 관리자는 사용자 신원을 확인해야 한다.
- Git 원격은 회사 승인 비공개 저장소만 허용한다. 코드·이미지·Git에 DB/OAuth/Git 비밀값을 넣지 않는다.
- ADMIN은 개인 문서 본문에 기본 접근할 수 없다. 서버·DB·Git 운영자는 기술적으로 접근 가능하므로 운영 권한을 제한하고 고지한다.
- v0.9 파일럿에는 승인된 낮은 민감도 데이터만 저장한다. 외부 AI 사용 시에도 회사 승인 도구 및 데이터 등급을 따른다.

## 7. 제외 범위와 수용 기준

### 제외

회사 SSO/OIDC, 자동 조직 동기화, 멀티팀·멀티테넌시, 공개 링크, 실시간 공동 편집, 문서 댓글/승인, 자동 AI·RAG, 첨부 파일, 영구 삭제 보장, HA·멀티 인스턴스.

### 수용 기준

- 신규 가입은 항상 `PENDING`; 승인 전 개인·팀 문서와 검색 기능 모두 거부된다.
- 개인 문서가 다른 사용자의 직접 UUID 조회·목록·검색·Tag·Synthesis에서 노출되지 않는다.
- 명시적으로 공유한 팀 문서만 다른 활성 구성원에게 보인다.
- Re-index는 문서 UUID·소유자·범위를 복구하되 계정 권한을 승격하지 않는다.
- 회사 네트워크 경계, 데이터 등급, 승인된 Git 원격 및 권한 DB 백업을 운영 책임자가 확인한다.

## 8. 관련 기준

- [v0.9 Master](./ai-thinking-archive-v0.9-master.md)
- [v0.9 Technical Specification & KPI](./ai-thinking-archive-v0.9-metrics-tech.md)
- [v0.9 Executive Summary](./ai-thinking-archive-v0.9-summary.md)
- [v0.9 Implementation & Operations](./ai-thinking-archive-v0.9-impl-ops.md)
