---
title: "AI Thinking Archive v0.9.1 - Product & Architecture Specification"
status: draft
version: "0.9.1"
based_on: "0.9.0"
created_at: "2026-12-01"
drafted_by: mixed
description: "개인 문서와 명시적 팀 공유, 관리자 가입 승인을 사용자 흐름으로 설명하는 v0.9.1 제품·아키텍처 명세"
---

# AI Thinking Archive v0.9.1 - Product & Architecture Specification

> 본 문서는 [v0.9.1 Master](./ai-thinking-archive-v0.9.1-master.md)의 파생 문서다. 요구사항은 Master에서만 정의하고, 이 문서는 사용자 흐름으로 설명한다. 각 항목의 괄호 안 ID는 Master의 요구사항이다. 충돌 시 Master를 우선한다.

## 1. 제품 정의

AI 대화와 개인 지식을 Markdown 원본 및 Git 이력으로 보존하고, 사용자가 선택한 문서만 팀에 공유하는 단일 팀용 내부 파일럿이다([Master §1](./ai-thinking-archive-v0.9.1-master.md#1-v091-방향)).

- 개인 공간과 팀 공간을 같은 앱에서 제공한다.
- 신규 계정은 GitHub OAuth로 가입할 수 있지만 ADMIN 승인 전까지 서비스를 이용할 수 없다(AUTH-02).
- 승인된 사용자의 새 문서는 개인 공간에 생성된다. 팀 공유는 문서 소유자가 명시적으로 실행한다(ARC-05). 팀 공간에 바로 만들 수 있는지는 미결이다(OPEN-01).
- 외부 AI를 통한 정리·Synthesis는 사용자 주도다. 앱은 문서를 외부 AI로 전송하지 않는다(SRCH-05).
- 목표 사용 규모는 승인된 사용자 5~10명, 단일 팀, 단일 앱 인스턴스다(ASM-01, ARC-07).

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

- 신규 OAuth 사용자는 안정된 GitHub 숫자형 ID로 등록하고 `PENDING` 상태로 둔다(AUTH-01, AUTH-02).
- `PENDING`은 대기 안내와 로그아웃만 가능하다. `PENDING`, `REJECTED`, `DISABLED` 사용자는 문서 데이터에 접근할 수 없고, 기존 세션도 요청마다 다시 확인한다(AUTH-02, AUTH-04).
- ADMIN은 대기 계정의 신원을 확인하고 승인·거부하거나 기존 계정을 비활성화한다. 세 동작 모두 감사 이벤트로 기록한다(AUTH-03).
- 최초 ADMIN은 `BOOTSTRAP_ADMIN_GITHUB_ID`로 구성한다. 활성 ADMIN이 없는 복구 상황은 자동 승격하지 않고 제한된 오프라인 복구 절차로만 처리한다(AUTH-05, [Impl-Ops §7](./ai-thinking-archive-v0.9.1-impl-ops.md#사용자-승인역할-db-유실)).
- 비활성화된 사용자의 문서는 삭제·이전하지 않고 비공개로 남는다(AUTH-07).
- GitHub OAuth는 회사 구성원 여부를 증명하지 않는다. 소속 확인은 ADMIN의 책임이다(AUTH-06). 확인 방법은 OPEN-05에서 정한다.

### 2.2 접근 행렬

접근 행렬의 원본은 [Master §5.2](./ai-thinking-archive-v0.9.1-master.md#52-접근-행렬-authz-01)(AUTHZ-01)다. 사용자 입장에서 요약하면 다음과 같다.

| 리소스/기능 | ACTIVE MEMBER | ADMIN |
|---|---|---|
| 본인 개인 문서 | 조회·검색·수정·보관·팀 공유 | 같음 |
| 타인 개인 문서 | 접근 거부 | 접근 거부 |
| 팀 문서 | 조회·검색, 본인 작성 문서 수정/공유 해제/보관 | 조회·검색·수정·공유 해제·보관 |
| 팀 공간에 바로 생성 | 미결 (OPEN-01) | 미결 (OPEN-01) |
| 보관 문서 복원 | 미결 (OPEN-08) | 미결 (OPEN-08) |
| 가입 대기 사용자 관리 | 접근 거부 | 조회·승인·거부·비활성화 |
| Re-index 및 시스템 운영 | 접근 거부 | 허용 |
| ADMIN 권한 변경 | 접근 거부 | 별도 승인된 운영 절차만 |

권한은 화면 노출 여부가 아니라 모든 서버 측 요청에서 확인한다. UUID를 알고 있어도 권한이 생기지 않는다(AUTHZ-02). ADMIN 권한은 개인 문서를 열람할 수 있는 권한이 아니다(AUTHZ-03, ARC-04).

## 3. 문서 접근과 공유 흐름

### 3.1 생성

1. 인증된 `ACTIVE` 사용자가 내용을 입력한다.
2. 서버가 `uuid`, `owner_id`, `scope=private`, 생성·갱신 시각을 설정한다(DOC-03).
3. Front Matter를 안전하게 파싱·검증하고 Markdown 원본을 확정한다(STO-01, DOC-06).
4. 문서 검색 인덱스와 감사 이벤트를 저장한다. 실패하면 파일은 남기고 `INDEX_DIRTY`로 알린다(STO-02).
5. Git 커밋 결과를 저장 결과와 별도로 알린다. 실패하면 `GIT_DIRTY`로 알린다(STO-02).

### 3.2 팀 공유와 공유 해제

공유(개인→팀):

1. 개인 문서 소유자가 명시적 공유 동작을 선택하고 확인한다(STO-03).
2. 서버가 소유권·활성 계정·문서 버전을 다시 확인한다(AUTHZ-02, STO-07).
3. 파일을 `private/{githubId}/`에서 `team/`으로 이동하고 Front Matter `scope`를 `team`으로 갱신한다(STO-04).
4. DB 인덱스를 갱신하고 `DOCUMENT_SHARED` 감사 이벤트를 기록한다(DATA-03).
5. 이동이나 DB 반영이 실패하면 원복을 시도한다. 원복도 실패하면 `RECONCILE_REQUIRED`를 운영자에게 노출한다(STO-04).

공유 해제(팀→개인)는 소유자 또는 ADMIN이 같은 순서를 반대 방향으로 수행하고 `DOCUMENT_UNSHARED`를 기록한다. 파일은 소유자의 `private/{githubId}/`로 돌아간다.

유형 변경은 파일을 옮기지 않는 일반 수정이다(STO-04).

팀 공유는 문서가 팀 활성 사용자에게 열람 가능해짐을 뜻한다. 운영자는 파일·DB·Git 운영 권한으로 문서에 접근할 수 있으므로 사용자에게 분명히 고지한다(ARC-06, SEC-07).

### 3.3 보관과 영구 삭제

- 보관은 활성 공간에서 `.archive/`로 파일을 이동하고 검색 인덱스에서 제거하는 논리적 삭제다(STO-05).
- 보관된 문서는 목록·검색·Tag·Re-index에 나오지 않는다(STO-06, IDX-02).
- 보관은 Git 이력의 내용까지 지우지 않는다. 영구 삭제나 규제 데이터 보존 보장은 v0.9.1 범위가 아니다(STO-06).
- 영구 삭제 의무가 있는 데이터는 저장하지 않는다(SEC-08).
- 보관 문서를 누가 어떻게 복원하는지는 미결이다(OPEN-08).

## 4. 원본과 Front Matter

### 경로

```text
contents/
├── private/{githubId}/{yyyyMMdd}-{uuid}.md
├── team/{yyyyMMdd}-{uuid}.md
└── .archive/                 # 비활성화, Re-index 제외
```

전체 서버 경로는 [Master DOC-01](./ai-thinking-archive-v0.9.1-master.md#61-저장-경로)에 있다.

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

- 파일명은 전체 UUID를 포함해 바꾸지 않는다. 공유 범위가 바뀌면 디렉터리만 바뀌고, UUID와 URL은 유지한다(DOC-02).
- `uuid`, `scope`, `owner_id`, `created_at`은 서버 소유 값이다. `keywords`가 Tag다(DOC-03).
- 유형, 제목, 요약 제한은 DOC-04, Tag 규칙은 DOC-05, 크기와 YAML 제한은 DOC-06, 시각은 DOC-07을 따른다.
- 파일은 소문자 값(`private`, `decision`), DB는 대문자 값(`PRIVATE`, `DECISION`)을 쓴다(DOC-08).

## 5. 저장 및 복구 원칙

- Markdown 파일이 문서의 원본이며, MySQL의 문서 검색 인덱스는 다시 만들 수 있다(ARC-01, DATA-05).
- 사용자 등록 상태, 승인·거부, 역할, 감사 이력은 MySQL의 권한 데이터이며 파일에서 복구할 수 없다. 별도 암호화 DB 백업이 필요하다(ARC-02, OPS-06).
- 파일 확정 후 인덱스 반영이 실패해도 파일을 지우지 않고 `INDEX_DIRTY`를 표시한다. Git 커밋 실패는 `GIT_DIRTY`와 복구 안내를 제공한다(STO-02).
- Re-index는 전체 파일을 먼저 검증하고 DB와 대조한 뒤 문서 인덱스만 교체한다. 불일치가 있으면 이전 인덱스를 유지한다. 기존 사용자의 승인/역할은 바꾸지 않고, 소유자 계정이 없으면 `PENDING` placeholder만 만든다(IDX-01~06).
- 같은 문서의 동시 수정(STO-07), Re-index와 파일 변경(STO-08), 앱 Commit과 백업 Push(STO-09)를 각각 잠금으로 보호한다.

## 6. 신뢰·보안 경계

- 서비스는 내부 접속 경로 뒤에서만 제공하고 앱 포트를 외부에 공개하지 않는다(SEC-01).
- GitHub OAuth만으로 회사 소속을 보증하지 않는다. 관리자가 사용자 신원을 확인한다(AUTH-06).
- Git 원격은 비공개 저장소만 허용한다. 코드·이미지·Git에 DB/OAuth/Git 비밀값을 넣지 않는다(SEC-06).
- ADMIN은 개인 문서 본문에 기본 접근할 수 없다. 서버·DB·Git 운영자는 기술적으로 접근할 수 있으므로 운영 권한을 제한하고 고지한다(SEC-07).
- 파일럿에는 낮은 민감도 데이터만 저장한다(SEC-08).
- 사내 승인을 받을 수 없으므로(F-01), 내부 접속 경로·Git 원격·데이터 등급을 무엇으로 정할지는 미결이다(OPEN-05).

## 7. 제외 범위와 수용 기준

### 제외

[Master §3 명시적 제외](./ai-thinking-archive-v0.9.1-master.md#명시적-제외)를 따른다.

### 수용 기준

| 수용 기준 | 요구사항 | 테스트 |
|---|---|---|
| 신규 가입은 항상 `PENDING`이고, 승인 전 개인·팀 문서와 검색 기능이 모두 거부된다. | AUTH-02, AUTH-04 | T-02, T-03 |
| 개인 문서가 다른 사용자의 직접 UUID 조회·목록·검색·Tag·Synthesis에서 노출되지 않는다. | AUTHZ-02, SRCH-01, SRCH-02 | T-09, T-10 |
| 명시적으로 공유한 팀 문서만 다른 활성 구성원에게 보인다. | ARC-05, STO-03 | T-11, T-12 |
| Re-index는 문서 UUID·소유자·범위를 복구하되 계정 권한을 승격하지 않는다. | IDX-04, IDX-05 | T-25 |
| 네트워크 경계, 데이터 등급, Git 원격, 권한 DB 백업을 운영 책임자가 확인한다. | DONE-09 | OPEN-05 결정 후 정함 |

테스트의 상세는 [Tech §4](./ai-thinking-archive-v0.9.1-metrics-tech.md#4-테스트-카탈로그)에 있다.

## 8. 관련 문서

- [v0.9.1 Master](./ai-thinking-archive-v0.9.1-master.md)
- [v0.9.1 Technical Specification & KPI](./ai-thinking-archive-v0.9.1-metrics-tech.md)
- [v0.9.1 Implementation & Operations](./ai-thinking-archive-v0.9.1-impl-ops.md)
- [v0.9.1 Executive Summary](./ai-thinking-archive-v0.9.1-summary.md)
