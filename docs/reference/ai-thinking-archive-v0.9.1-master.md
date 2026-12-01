---
title: "AI Thinking Archive v0.9.1 - Internal Hybrid Workspace"
status: draft
version: "0.9.1"
based_on: "0.9.0"
created_at: "2026-12-01"
drafted_by: mixed
description: "개인 지식 아카이브를 개인 공간과 선택적 팀 공유를 지원하는 사내 파일럿으로 발전시키기 위한 단일 기준 명세. v0.9.0의 문서 간 불일치를 정리하고 요구사항 ID로 문서를 연결했다."
---

# AI Thinking Archive v0.9.1 - Internal Hybrid Workspace

> **상태:** Draft. v0.9.1은 사내 소규모 파일럿 기준이며, 보안·컴플라이언스 승인을 대체하지 않는다. 사내 승인을 받을 수 없다는 사실(§13.1 F-01)에 따른 대체 조건은 아직 정하지 않았다(OPEN-05).
>
> **기준 문서:** 본 문서가 v0.9.1의 단일 제품·아키텍처·기술 기준이다. 파생 문서와 충돌하면 본 문서를 우선한다. v0.9.0 문서는 이력으로만 참조한다(§16).

## 0. 문서 체계와 연결 규칙

### 0.1 문서 구성

| 문서 | 역할 | 이 문서가 원본(SSoT)인 정보 |
|---|---|---|
| Master (본 문서) | 단일 기준 | 요구사항(ID), 전제, 완료 기준(DONE), 미결 사항(OPEN), 추적 표, 변경 내역 |
| [Product & Architecture](./ai-thinking-archive-v0.9.1-spec.md) | 제품·흐름 설명 | 사용자 상태 흐름도, 생성·공유·보관 흐름 설명 |
| [Technical Specification & KPI](./ai-thinking-archive-v0.9.1-metrics-tech.md) | 기술·측정 | 기술 스택, DDL, 값 표기 대응, 테스트 카탈로그(T), 성능 목표, KPI(K) |
| [Implementation & Operations](./ai-thinking-archive-v0.9.1-impl-ops.md) | 실행·운영 | 일정(Day), Cut-line, 배포 체크리스트, Runbook, 증거 목록(EV) |
| [Executive Summary](./ai-thinking-archive-v0.9.1-summary.md) | 요약 | 없음 (모두 다른 문서의 요약) |

### 0.2 ID 체계

| 접두어 | 의미 | 정의 위치 |
|---|---|---|
| `F-`, `ASM-` | 확인한 사실, 가정 | Master §13 |
| `ARC-` | 아키텍처 불변 원칙 | Master §4 |
| `AUTH-`, `AUTHZ-` | 계정·가입, 권한 | Master §5 |
| `DOC-`, `DATA-` | 문서·파일 규격, 저장 모델 | Master §6 |
| `STO-`, `IDX-` | 저장·수정·보관·동시성, Re-index | Master §7 |
| `SRCH-` | 검색·Tag·Synthesis | Master §8 |
| `SEC-` | 보안·네트워크 | Master §9 |
| `OPS-` | 운영·백업·복구 | Master §10 |
| `DONE-` | 완료 기준 | Master §11 |
| `OPEN-` | 사람이 정해야 할 미결 사항 | Master §13 |
| `T-` | 테스트 | [Tech §4](./ai-thinking-archive-v0.9.1-metrics-tech.md#4-테스트-카탈로그) |
| `K-` | KPI | [Tech §6](./ai-thinking-archive-v0.9.1-metrics-tech.md#6-제품-kpi) |
| `D1`~`D19` | 일정 일차 | [Impl-Ops §2~3](./ai-thinking-archive-v0.9.1-impl-ops.md#2-기본-구현-계획-15영업일) |
| `EV-` | 검증 증거 | [Impl-Ops §8](./ai-thinking-archive-v0.9.1-impl-ops.md#8-테스트-증거-및-릴리스-판정) |

### 0.3 연결 규칙

- 요구사항은 Master에서만 정의한다. 파생 문서는 요구사항을 설명하거나 구체화할 때 ID를 적는다.
- 테스트(T)는 검증하는 요구사항 ID를, 증거(EV)는 담는 테스트 ID를, 완료 기준(DONE)은 근거가 되는 테스트와 증거 ID를 적는다. 이렇게 `요구사항 → 테스트 → 증거 → 완료 기준`이 끊기지 않게 한다(§14).
- 숫자·상태 이름·값이 문서 사이에서 다르면 Master를 따르고, 파생 문서를 고친다.
- 미결 사항(OPEN)에 걸린 요구사항은 해당 OPEN이 정해지기 전까지 구현 기준으로 쓰지 않는다.

## 1. v0.9.1 방향

### 1.1 제품 방향

개인 지식 저장과 회사 팀 지식 공유를 한 제품에서 제공한다.

- **개인 공간:** 문서 소유자만 애플리케이션에서 조회·수정·보관한다.
- **팀 공간:** 명시적으로 공유한 문서를 활성 팀원이 함께 조회하고 검색한다.
- **외부 AI:** 본문 정리와 Synthesis는 사용자가 직접 수행한다. 애플리케이션은 문서를 외부 AI로 전송하지 않는다.
- **범위:** 회사 한 팀의 폐쇄형 파일럿. 다중 회사·다중 팀·고가용성은 목표로 삼지 않는다.

계획의 전제(사실과 가정)는 §13.1에 모은다.

## 2. v0.8 계열에서 발견한 문제와 조치

| 우선순위 | 문제 | 조치 | 관련 ID |
|---|---|---|---|
| P0 | v0.8.x 문서 사이에 파일명, 보안 테스트 수, 삭제 순서, 락 위치, 서비스 방식이 다름 | Master 하나를 기준으로 삼고 요구사항 ID로 파생 문서를 연결 | §0, §12 |
| P0 | 개인용 모델에는 사용자 소유권·문서 가시성·공유 권한이 없어 다중 사용자 적용 시 데이터 노출 위험 | DB 조회·검색·Tag·Re-index 모두 사용자와 `scope`를 기준으로 인가 | AUTHZ-01~03, SRCH-01 |
| P0 | 고정 허용목록은 온보딩을 막고, 가입 즉시 활성화하면 사내 문서가 노출될 수 있음 | OAuth 가입은 허용하되 기본 `PENDING`, ADMIN 승인 후에만 사용 | AUTH-02, AUTH-03 |
| P0 | 사용자 승인·역할은 Markdown 파일에서 재생성할 수 없는 권한 데이터 | 문서 인덱스 재생성과 사용자·승인·감사 데이터 백업을 분리 | ARC-02, DATA-05, OPS-06 |
| P0 | 파일 저장 후 DB 실패 및 Git 실패 시 사용자 상태와 재처리 방법이 불충분 | 파일·인덱스·Git 결과를 분리해 알리고 `INDEX_DIRTY`, `GIT_DIRTY`와 복구 절차를 정의 | STO-01, STO-02 |
| P0 | Re-index, 보관, 공유 범위 변경의 실패·보상 동작이 완결되지 않음 | 선검증, 잠금, 이동, 트랜잭션 및 보상 실패 상태를 정의 | STO-04, STO-05, IDX-01~06 |
| P1 | 테스트 기준에 다중 사용자 IDOR, 검색 결과·Tag 경유 정보 유출 검증이 없음 | 권한 경계 테스트를 필수화 | T-09, T-10 |
| P1 | KPI의 Git 커밋 수가 사용자 활동을 대표하는지 불명확하고 검색 Acceptance 데이터셋이 없음 | 문서화된 쿼리셋·기대 결과와 실제 사용일 기준 지표 사용 | SRCH-04, K-03, K-04 |
| P1 | SSH Tunnel 전제와 여러 사내 사용자의 접속 방식이 맞지 않을 수 있음 | 앱은 localhost에 바인딩하고 내부 경로 뒤에서 제공 | SEC-01, OPEN-05 |
| P1 | 보관이 Git 이력에 남아 영구 삭제를 보장하지 않음 | “보관”과 “영구 삭제”를 구분. 영구 삭제는 제공하지 않음 | STO-06 |
| P2 | 기본 구현 기간만으로는 파일럿 5영업일과 최종 안정화를 모두 담기 어려움 | 15영업일 기본 구현에 달력상 여유를 더해 12월 29일까지 마침 | ASM-03 |

## 3. 제품 범위

### Must

| 항목 | 요구사항 ID |
|---|---|
| GitHub OAuth 가입, `PENDING` 승인 흐름, bootstrap ADMIN, 계정 비활성화, `MEMBER`/`ADMIN` 역할 | AUTH-01~08 |
| ADMIN 전용 가입 승인/거부 및 계정 상태 관리 | AUTH-03 |
| 개인 문서 CRUD 및 명시적 팀 공유, 팀 문서 조회·검색·Tag 필터 | AUTHZ-01, STO-01, STO-03, SRCH-01~03 |
| Markdown 파일이 문서 원본, MySQL은 재생성 가능한 문서 인덱스와 재생성할 수 없는 계정·승인 데이터 | ARC-01, ARC-02, DATA-01~05 |
| 원자적 파일 저장, 안전한 Front Matter 파싱, 검색·렌더링의 XSS 방어 | STO-01, DOC-06, SEC-05 |
| 파일 원본을 검증한 뒤 인덱스를 교체하는 Re-index | IDX-01~06 |
| 파일별 수정·삭제·공유 범위 변경 인가와 동시 수정 방지 | AUTHZ-02, STO-07 |
| Git 로컬 이력 및 비공개 원격 저장소 백업, 상태 확인과 수동 복구 Runbook | OPS-04, OPS-05 |
| 개인/팀 권한, IDOR, 검색 누출, CSRF, XSS, 경로 조작을 포함한 자동화 테스트 | T-01~T-17 |
| 최소 운영 가시성: 서비스 상태, 인덱스 불일치, Git 작업 실패, 마지막 성공 백업 시각 | OPS-07 |

### 명시적 제외

- 회사 SSO/OIDC, 자동 조직 동기화, 여러 팀/회사/워크스페이스
- 공개 링크, 익명 접근, 실시간 공동 편집, 댓글·문서 내용 승인 워크플로우
- 서버 내부 AI API, 자동 Synthesis, RAG, Vector DB, 외부 SaaS 자동 전송
- 파일 첨부, 대량 Import, 복잡한 관리자 대시보드, 모바일 앱
- 규제·기밀 데이터의 보존/삭제 보장, 법적 감사 시스템
- 다중 앱 인스턴스, 무중단 배포, HA·수평 확장

## 4. 아키텍처와 신뢰 경계

```text
Browser ── HTTPS / 내부 접속 경로(OPEN-05) ── Spring Boot
                                              ├─ Markdown files (document source of truth)
                                              ├─ MySQL (rebuildable document index + authoritative account state)
                                              └─ private Git remote (document history / backup)
External AI: user-mediated only; application never sends content to it
```

### 불변 원칙

- **ARC-01** 문서 Markdown 원본 > 문서 검색 인덱스 > 로컬 Git 이력 > 원격 Push.
- **ARC-02** 사용자 승인·역할·감사 상태는 MySQL의 권한 데이터이며 파일에서 재생성할 수 없다. 보호된 DB 백업/복구 대상으로 별도 취급한다(OPS-06).
- **ARC-03** 앱이 권한을 검사하기 전에 문서 메타데이터, 제목, 검색 결과, Tag 개수, 파일 경로를 노출하지 않는다.
- **ARC-04** 개인 문서는 소유자만 앱에서 접근한다. `ADMIN`도 개인 본문을 자동 열람하지 못한다.
- **ARC-05** 팀 공유는 문서 소유자의 명시적 동작이다. 기본값은 개인 공간이다.
- **ARC-06** 파일 시스템 또는 Git 관리자 권한은 애플리케이션 권한 경계를 우회할 수 있다. 이를 “운영자에게도 비공개”라고 표현하지 않는다(SEC-07).
- **ARC-07** 한 번에 한 앱 인스턴스만 실행한다. 멀티 인스턴스/공유 파일시스템은 지원하지 않는다.

## 5. 인증 및 권한 모델

### 5.1 계정

- **AUTH-01** 로그인 성공 후 GitHub의 변경되지 않는 숫자형 `id`를 내부 사용자 키로 사용한다. GitHub 로그인명은 표시용이며 권한 키가 아니다.
- **AUTH-02** 신규 계정은 `PENDING`으로 저장한다. `PENDING` 사용자는 가입 대기 안내와 로그아웃 외에 문서·검색·Tag·Synthesis·관리 기능에 접근할 수 없다.
- **AUTH-03** ADMIN 전용 가입 관리 화면에서 구성원 신원을 확인한 뒤 `ACTIVE` 승인 또는 `REJECTED` 거부를 수행하고, 기존 계정을 `DISABLED`로 비활성화할 수 있다. 승인·거부·비활성화는 CSRF 보호 및 감사 기록 대상이다.
- **AUTH-04** 사용자 상태는 `PENDING`, `ACTIVE`, `REJECTED`, `DISABLED`로 관리한다. 기존 세션도 요청마다 상태를 재검증하며, `ACTIVE`가 아닌 계정은 서비스 데이터에 접근할 수 없다.
- **AUTH-05** `BOOTSTRAP_ADMIN_GITHUB_ID`는 사용자 테이블이 비어 있는 최초 설치에서만 ADMIN을 생성하는 배포 설정이다. 기존 계정의 상태나 역할을 매번 덮어쓰지 않는다. 하드코딩된 계정·비밀번호와 “첫 가입자를 ADMIN으로 승격”하는 규칙은 금지한다. 사용자 행은 있지만 활성 ADMIN이 없으면 자동 승격하지 않고, 서비스 정지·DB 백업 후 실행하는 제한된 오프라인 복구 절차만 허용한다. 복구 대상은 설정된 bootstrap ID로 한정하고, 작업자·시각·결과를 운영 기록에 남긴다([Impl-Ops §7](./ai-thinking-archive-v0.9.1-impl-ops.md#사용자-승인역할-db-유실)).
- **AUTH-06** GitHub OAuth는 회사 소속을 증명하지 않는다. 가입은 내부 네트워크 경계 안에서만 허용하고(SEC-02) ADMIN이 구성원 여부를 확인한다. 내부 경계를 무엇으로 할지는 OPEN-05에 걸려 있다.
- **AUTH-07** 사용자가 승인 후 비활성화되어도 문서는 자동 삭제·이전하지 않는다. 개인 문서는 계속 비공개이며 소유권 이전 UI는 없다.
- **AUTH-08** OAuth callback URL은 실제 배포 도메인과 일치시킨다. 도메인·인증서가 준비되지 않으면 SSH Tunnel을 임시 대안으로 쓰되 외부 공개 바인딩은 금지한다(OPEN-05).

### 5.2 접근 행렬 (AUTHZ-01)

| 작업 | ACTIVE MEMBER | ADMIN |
|---|---|---|
| 본인 개인 문서 조회/검색/수정/보관 | 허용 | 허용 |
| 타인 개인 문서 조회 또는 수정 | 거부 | 거부 (ARC-04) |
| 본인 개인 문서를 팀에 공유 | 허용 | 허용 |
| 팀 문서 조회/검색/Tag 필터 | 허용 | 허용 |
| 팀 공간에 바로 문서 생성 | 미결 (OPEN-01) | 미결 (OPEN-01) |
| 본인이 작성한 팀 문서 수정/공유 해제/보관 | 허용 | 허용 |
| 타인이 작성한 팀 문서 수정/공유 해제/보관 | 거부 | 허용 |
| 보관 문서 복원 | 미결 (OPEN-08) | 미결 (OPEN-08) |
| 가입 대기 사용자 목록 조회, 승인/거부, 계정 비활성화 | 거부 | 허용 |
| Re-index 및 시스템 운영 | 거부 | 허용 |
| ADMIN 역할 부여/회수 | 거부 | bootstrap 또는 별도 승인된 운영 절차만 |

`PENDING`, `REJECTED`, `DISABLED` 사용자의 접근은 AUTH-02, AUTH-04를 따른다.

- **AUTHZ-02** 모든 목록, 상세, 검색, Tag 카운트, Synthesis 대상 선택, 수정, 보관, 복원에 같은 서버 측 접근 제어를 적용한다. URL의 UUID를 알고 있다는 사실은 접근 권한이 아니다. 화면에 버튼을 숨기는 것은 접근 제어가 아니다.
- **AUTHZ-03** ADMIN 권한은 다른 사용자의 개인 문서 권한을 포함하지 않는다. `PENDING` 사용자 관리 권한만 추가된다.

## 6. 문서 및 파일 규격

### 6.1 저장 경로

- **DOC-01** 저장 경로는 다음과 같다.

```text
/srv/ai-thinking-archive/
├── contents/                 # Git root; private/와 team/만 앱 문서 경로
│   ├── private/{githubId}/
│   ├── team/
│   └── .archive/              # 앱 목록 및 Re-index에서 제외
├── run/archive-git.lock       # 앱 Git 작업과 백업 작업이 공유하는 단일 락 (STO-09)
├── config/                    # Git 제외, 권한 0600
└── scripts/                   # 검토된 백업/복구 스크립트
```

- **DOC-02** 각 문서의 파일명은 `{yyyyMMdd}-{full-uuid}.md`로 고정한다. UUID는 전체 36자리이며 제목·유형이 바뀌어도 파일명을 바꾸지 않는다. 디렉터리는 공유 범위가 바뀔 때만 바뀐다(STO-04). 상대 경로만 DB에 저장하고, 서버가 허용한 루트 하위 경로인지 검증한다.

### 6.2 Front Matter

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

- **DOC-03** `uuid`, `scope`, `owner_id`, `created_at`은 서버 소유 필드다. 입력값을 그대로 신뢰하지 않는다. Front Matter의 `keywords`가 화면과 문서에서 말하는 Tag다.
- **DOC-04** 유형은 `thought`, `design`, `decision`이다. 제목은 1~200자, 요약은 최대 1,000자다. 필수 문자열은 빈 값과 제어문자를 거부한다. 제목·요약·유형은 서버 DTO 검증과 Front Matter 재파싱에서 모두 검사한다.
- **DOC-05** Tag는 최대 6개, 개당 50자이며 한글·영문 소문자·숫자·하이픈만 허용한다. 앞뒤 공백 제거, 영문 소문자화, 내부 공백 하이픈화, 연속 하이픈 축약, 중복 제거를 적용한다. 쉼표, `%`, `_`, `/` 등은 거부한다.
- **DOC-06** 파일당 본문 포함 입력 상한은 1 MiB다. YAML Alias 확장을 금지하고 Safe Loader를 사용한다.
- **DOC-07** 시각은 UTC ISO-8601로 저장한다. DB 세션 및 화면 표시 시간대를 별도 설정한다.
- **DOC-08** 같은 값을 파일과 DB에서 다르게 표기한다. 파일(Front Matter)은 소문자(`private`, `team`, `thought`, `design`, `decision`), DB는 대문자(`PRIVATE`, `TEAM`, `THOUGHT`, `DESIGN`, `DECISION`)를 쓰고, 애플리케이션이 변환한다. 대응 표는 [Tech §2.4](./ai-thinking-archive-v0.9.1-metrics-tech.md#24-파일과-db의-값-표기-대응-doc-08)에 있다.

### 6.3 최소 저장 모델

DDL은 [Tech §2](./ai-thinking-archive-v0.9.1-metrics-tech.md#2-저장-모델-및-ddl-기준)에 있다.

- **DATA-01** `users`: GitHub ID, 선택적 표시명, 역할, 계정 상태, 가입/승인 행위자와 시각, 생성·갱신 시각. Re-index가 소유자 ID만 발견한 경우 표시명이 없는 `PENDING` placeholder를 허용한다(IDX-04).
- **DATA-02** `documents`: 내부 PK, UUID, 상대 파일 경로, 소유자 ID, `scope`, 유형, 제목, 요약, 정규화 Tag, 생성·갱신 시각, 낙관적 버전. 원문 본문은 저장하지 않는다.
- **DATA-03** `audit_events`: 사용자 가입·승인·거부·비활성화와 문서 생성·수정·공유·공유 해제·보관 이벤트의 대상 ID, 행위자 ID, 시간, 변경 유형. 본문 복제나 열람 로그는 저장하지 않는다. 애플리케이션에서 일반 사용자에 대한 수정·삭제를 제공하지 않는다. 이벤트 목록은 [Tech §2.3](./ai-thinking-archive-v0.9.1-metrics-tech.md#23-감사-이벤트)에 있다.
- **DATA-04** 모든 스키마 변경은 Flyway migration으로 관리한다.
- **DATA-05** 문서 인덱스는 파일로 재생성할 수 있지만 `users`, 승인 상태, 역할, 감사 이력은 재생성할 수 없다(ARC-02). 문서 소유권은 Front Matter의 `owner_id`로 재생성하고, 승인·역할 상태는 파일에서 추정하지 않는다.

## 7. 저장·수정·보관·복구 계약

### 7.1 생성 및 수정

- **STO-01** 생성과 수정은 다음 순서로 처리한다.
  1. 인증, 사용자 활성 상태, 권한, 입력 크기, YAML/DTO/Tag를 검증한다.
  2. 서버 메타데이터를 생성하거나 기존 불변 메타데이터를 유지한다.
  3. UUID 단위 잠금을 획득하고 같은 디렉터리에 임시 파일을 작성·재파싱한다.
  4. 같은 파일시스템에서 `ATOMIC_MOVE`로 확정한다. 원자적 이동을 보장하지 못하면 비원자적 덮어쓰기로 조용히 전환하지 않고 명시적 오류를 반환한다.
  5. 문서 인덱스와 최소 감사 이벤트를 트랜잭션으로 갱신한다.
  6. 관리된 파일 경로만 Git에 stage/commit한다.
- **STO-02** 각 요청은 파일·DB·Git 결과를 하나의 성공/실패 값으로 뭉개지 않는다.
  - 파일 확정 후 DB 실패: 파일은 보존하고 `INDEX_DIRTY`(파일 저장 완료, 검색 인덱스 미갱신)로 표시한다. 이때 감사 이벤트가 누락될 수 있음을 운영 상태에 드러낸다.
  - Git 커밋 실패: `GIT_DIRTY`(저장 성공, Git 백업 미완료)로 표시하고 관리자 상태에서 재시도/복구할 수 있어야 한다.

### 7.2 범위 변경 및 보관

- **STO-03** 개인→팀 공유는 소유자만 수행하며 확인 UI를 거친다. 팀→개인 전환(공유 해제)은 소유자 또는 ADMIN만 수행한다. 공유와 공유 해제는 감사 이벤트로 남긴다.
- **STO-04** 공유 범위 변경은 파일 이동과 DB 갱신을 보상 가능한 순서로 처리한다. 이동 후 DB 갱신과 원복이 모두 실패하면 `RECONCILE_REQUIRED`로 운영자에게 노출하고 자동 성공 처리하지 않는다. 유형 변경은 경로에 영향이 없으므로 파일을 옮기지 않고 STO-01의 수정으로 처리한다.
- **STO-05** 보관은 파일을 `.archive/`로 먼저 이동하고 인덱스에서 제거한다. DB 작업이 실패하면 파일을 원래 위치로 복원한다. 복원도 실패하면 운영 장애로 기록한다.
- **STO-06** 보관된 문서는 활성 목록·검색·Tag·Re-index에서 제외된다. 보관은 영구 삭제가 아니며 Git 이력에도 내용이 남을 수 있다. Git 이력까지 제거하는 영구 삭제 기능은 제공하지 않는다. 데이터 보존/삭제 요구사항이 정해지기 전에는 민감 데이터를 입력하지 않는다(SEC-08).

### 7.3 동시성

- **STO-07** 같은 UUID의 쓰기는 문서별 잠금과 DB 낙관적 버전 검사를 사용한다.
- **STO-08** Re-index는 앱의 파일 변경과 동시에 실행되지 않도록 전역 유지보수 잠금을 사용한다.
- **STO-09** 앱 Commit과 백업 Push는 `/srv/ai-thinking-archive/run/archive-git.lock`을 공유한다. 저장소 내부에 락 파일을 만들지 않는다.
- **STO-10** 다중 인스턴스, 수동 파일 편집, 임의 Git 명령 실행은 지원하지 않는다. 운영 Runbook의 절차를 따른다.

### 7.4 Re-index

- **IDX-01** 전역 유지보수 잠금(STO-08)을 획득한다.
- **IDX-02** `private/`, `team/`의 Markdown만 스캔한다. `.git`, `.archive`, `.tmp`, 심볼릭 링크는 제외하고 링크를 따라가지 않는다.
- **IDX-03** 전체 파일을 사전 검증한다: 파일 크기, 필수 필드, UUID·경로 중복, 경로와 `scope`/소유자 일치, Tag·시간·유형 형식, 소유자 ID 형식.
- **IDX-04** 파일 소유자 레코드가 없으면 `PENDING` placeholder만 생성한다. 기존 사용자의 승인/역할은 변경하지 않는다. 해당 사용자가 나중에 로그인하면 ID로 매칭하고 계속 `PENDING`으로 둔다.
- **IDX-05** 파일 검증과 DB 대조가 모두 통과한 경우에만 문서 인덱스를 트랜잭션으로 교체한다. 검증/적재 실패 시 이전 인덱스를 유지한다.
- **IDX-06** 파일은 없고 DB에만 있는 문서가 발견되면 교체를 중단하고 이전 인덱스를 유지한다. 불일치 보고서를 남기며, 운영자가 원본을 확인하고 명시적으로 정리하기 전까지 해당 항목을 자동 삭제하지 않는다.

## 8. 검색, Tag 및 Synthesis

- **SRCH-01** 모든 쿼리는 권한 조건을 DB 조회 단계에 적용한다. 개인 검색은 `owner_id=currentUser`, 팀 검색은 활성 팀 문서만 포함한다. 결과를 받은 뒤 걸러 내지 않는다.
- **SRCH-02** Tag Exact Match는 정규화된 전체 Tag 단위로 일치시킨다. 개인 Tag 목록·개수에서 타인 개인 문서의 존재를 유추할 수 없어야 한다.
- **SRCH-03** Full-text 검색은 제목·요약·Tag만 대상으로 한다. 본문은 검색하지 않는다.
- **SRCH-04** 검색 품질은 버전 관리되는 고정 문서셋, 쿼리 20개, 쿼리별 기대 문서 ID 하나로 측정한다. Top-5 안에 기대 문서가 있는 쿼리 비율이 80% 이상(최소 16/20)이어야 한다. 권한 경계 테스트와 검색 품질 테스트를 분리한다.
- **SRCH-05** Synthesis는 사용자가 접근 가능한 문서만 선택한다. 개인 문서를 팀 Synthesis에 포함하려면 먼저 명시적으로 공유해야 한다. 앱은 외부 AI에 데이터를 전송하지 않는다. 앱 안에서 Synthesis가 어떤 기능인지는 OPEN-02에서 정한다.

## 9. 보안 및 사내 파일럿 운영 기준

- **SEC-01** 외부 인터넷에 앱 포트를 직접 공개하지 않는다. 내부 접속 경로 뒤에 두고, 앱 포트는 `127.0.0.1`에 바인딩한다. 내부 접속 경로는 OPEN-05에서 정한다. [TKIK001-D003](../../records/07.decision/TKIK001-D003.md)(`decided`): DuckDNS 도메인, 전용 포트, IP 허용 목록. D003의 미해결 질문을 정한 뒤 이 요구사항을 고친다.
- **SEC-02** 가입 요청은 내부 네트워크에서만 허용하고 로그인/가입 endpoint에 rate limit을 둔다. 승인 전 계정에는 어떠한 문서·사용자 목록·팀 데이터도 노출하지 않는다.
- **SEC-03** HTTPS 운영에서는 Secure, HttpOnly, SameSite 쿠키, CSRF 방어, CSP, HSTS(Proxy에서 TLS 종료 시)를 적용한다. 값은 [Tech §7](./ai-thinking-archive-v0.9.1-metrics-tech.md#7-운영-기술-기준)에 있다. [TKIK001-D004](../../records/07.decision/TKIK001-D004.md)(`decided`): 파일럿은 HTTP로 운영하고 `Secure` 쿠키·HSTS는 HTTPS를 적용하는 2027년으로 미룬다.
- **SEC-04** OAuth callback 및 허용 origin은 배포 도메인과 일치시킨다. 허용되지 않은 리디렉션을 금지한다.
- **SEC-05** Markdown HTML escape/URL 검증, 템플릿 출력 escape, Safe YAML, 입력 상한, 경로 정규화, 심볼릭 링크 차단을 적용한다.
- **SEC-06** Git은 비공개 원격 저장소만 사용한다. 자격 증명은 저장소와 이미지에 포함하지 않고 권한 제한된 환경 파일 또는 배포 비밀 저장소에서 주입한다. 어떤 원격을 쓸지는 OPEN-05에서 정한다.
- **SEC-07** ADMIN은 기본적으로 개인 문서 본문에 접근하지 않는다. OS·DB·Git 운영자는 기술적으로 데이터에 접근할 수 있으므로 그 권한을 명시적으로 관리하고 사용자에게 고지한다.
- **SEC-08** 파일럿은 낮은 민감도 데이터만 사용한다. 규제·개인정보·자격 증명·기밀 정보를 위한 보존·삭제·감사 보장은 제공하지 않는다. 사용자가 외부 AI에 문서를 수동으로 제공할 때도 허용된 도구와 데이터 등급을 따른다. 앱은 복사·붙여넣기 이후의 외부 전송을 통제하지 않는다. 허용 데이터 등급은 OPEN-05에서 정한다.

필수 보안·권한 테스트는 [Tech §4 테스트 카탈로그](./ai-thinking-archive-v0.9.1-metrics-tech.md#4-테스트-카탈로그)의 T-01~T-17, T-26이다.

## 10. 운영 및 복구

- **OPS-01** 런타임은 Rootless Podman/Quadlet이다. `archive` 서비스 계정의 systemd User Service/Timer로 실행하고 linger를 활성화한다. MySQL과 앱의 비밀값은 Git 저장소 외부에 둔다.
- **OPS-02** 앱 시작 시 DB 준비 완료를 확인하고 연결 실패를 재시도한다. 컨테이너 시작 순서만으로 준비 완료를 가정하지 않는다.
- **OPS-03** 앱 Commit 및 백업 스크립트는 고정된 허용 경로만 처리하며 `ProcessBuilder` 인자 배열을 사용하고 타임아웃·종료 코드·표준 오류를 기록한다.
- **OPS-04** 백업 서비스는 공용 락(STO-09) 획득 후 미커밋 변경을 검증·커밋한 뒤 Push한다. Push 성공 시각과 실패 이유를 관리 상태에서 확인할 수 있어야 한다.
- **OPS-05** 복구 훈련은 앱/DB 컨테이너 재기동, DB 인덱스 재생성, 파일 손상 복원, 새 서버 Git clone 및 Re-index, 백업 재시도를 포함한다. 절차는 [Impl-Ops §7 Runbook](./ai-thinking-archive-v0.9.1-impl-ops.md#7-백업복구-runbook)에 있다.
- **OPS-06** 사용자 승인/역할 변경 후와 최소 하루 한 번, 권한 DB를 별도 접근 제한 위치에 암호화 백업하고 성공 여부를 확인한다. Git 원격 백업은 Markdown 파일의 백업이지 승인 상태·역할·감사 기록·비밀 설정의 백업이 아니다. 비밀 설정 복구 절차도 별도로 둔다.
- **OPS-07** 관리 상태에 서비스 상태, 마지막 성공 Push, 실패 사유, 미커밋 변경(`GIT_DIRTY`), 인덱스 불일치(`INDEX_DIRTY`, `RECONCILE_REQUIRED`, Re-index 보고서)를 표시한다. 개인 문서 제목이나 본문을 일반 운영 로그에 남기지 않는다.

## 11. v0.9.1 완료 기준

각 기준의 근거 테스트와 증거는 §14에 있다.

- **DONE-01** 제품 완료 목표일은 **2026년 12월 29일**이다. 포트폴리오 문서 패키지는 **12월 30~31일**에 별도로 정리하며, 포트폴리오 정리가 제품 완료 기준을 대체하지 않는다.
- **DONE-02** 접근 행렬(AUTHZ-01)이 모든 문서 엔드포인트·검색·Tag·Synthesis에 적용되고 부정(deny) 테스트가 통과한다.
- **DONE-03** 12월 17~23일 중 5영업일 동안, 개인 공간과 팀 공간을 포함한 실제 파일럿 문서 20건 이상과 ADMIN 승인 사용자 2명 이상으로 사용한다.
- **DONE-04** 보안·권한 테스트가 전부 통과하고 Critical/High 결함이 0건이다.
- **DONE-05** 고정 검색 데이터셋의 Top-5 결과를 측정하고 기록한다. 목표는 80% 이상(SRCH-04)이다. 미달하면 검색을 릴리스 차단 요건으로 판단하고 임시 `LIKE` 전환을 검증한다.
- **DONE-06** 문서 인덱스를 잃은 뒤 문서 수·UUID·소유권·범위가 100% 복구되고, 기존 사용자 승인/역할은 별도 DB 백업에서 복원된다.
- **DONE-07** DB에만 있는 문서가 있는 Re-index 입력에서 기존 인덱스가 유지되고 불일치 보고서가 생성된다. 활성 ADMIN이 없는 계정 DB에서는 자동 승격이 없으며 제한된 오프라인 복구 절차가 검증된다.
- **DONE-08** 앱/DB 재기동, 원격 Git 복원, 재부팅, 백업 실패 재시도 훈련이 증거와 함께 성공한다.
- **DONE-09** 접속 방식, Git 원격, 파일럿 데이터 등급, 보존/삭제 제한을 운영 책임자가 승인한다. 사내 승인은 받을 수 없으므로(F-01), 이 기준을 무엇으로 대신할지는 OPEN-05에서 정한다.
- **DONE-10** 위 기준을 달성하기 전 상태는 **Internal Alpha**다. 충족한 뒤에도 보안·조직 정책 검토 전까지 **Internal Pilot**로 표시한다.

## 12. 이전 버전에서 이어받을 규칙과 폐기할 규칙

| 주제 | 기준 | 관련 ID |
|---|---|---|
| 원본 파일명 | 전체 UUID 사용. 8자리 축약 UUID는 폐기 | DOC-02 |
| 보안 테스트 수 | 고정 숫자 대신 테스트 카탈로그(T)를 기준으로 함 | T-01~T-34 |
| 보관 순서 | 파일 이동 선행, DB 제거 후 Git 이력. 보상 실패는 명시적 운영 오류 | STO-05 |
| 락 경로 | `/srv/ai-thinking-archive/run/archive-git.lock` 하나만 사용 | STO-09 |
| 서비스 방식 | 단일 Rootless systemd User Service/Timer로 통일 | OPS-01 |
| Tag | 한글/영문 소문자/숫자/하이픈 허용. 프롬프트도 같은 규칙 사용 | DOC-05 |
| 원격 백업 | 비공개 저장소만 허용. Push만으로 미커밋 변경이 백업된 것으로 보지 않음 | SEC-06, OPS-04 |
| 가입 | GitHub OAuth 자기 가입, 기본 `PENDING`, ADMIN 승인 후 `ACTIVE` | AUTH-02, AUTH-03 |
| 최초 ADMIN | `BOOTSTRAP_ADMIN_GITHUB_ID`로 명시적 생성. 첫 가입자 자동 승격 금지 | AUTH-05 |
| 사용자 범위 | 개인 단독에서 승인 기반 단일 팀 하이브리드로 확장. SSO와 멀티팀은 제외 | §3 |
| 실패 상태 이름 | `INDEX_DIRTY`, `GIT_DIRTY`, `RECONCILE_REQUIRED`. v0.9.0의 `DIRTY`는 폐기 | STO-02, STO-04 |

## 13. 전제와 미결 사항

### 13.1 확인한 사실과 가정

| ID | 내용 | 구분 |
|---|---|---|
| F-01 | 회사에서 접속 경로, Git 원격, 데이터 등급에 대한 사내 승인을 받을 수 없다. | 사실 (Sun&Moon 확인, 2026-12-01) |
| ASM-01 | 파일럿은 OAuth 가입 후 ADMIN이 승인한 5~10명 내외로 시작한다. 단일 인스턴스, 단일 팀, 단일 운영 서버로 배포한다. | 가정 |
| ASM-02 | 개발자는 1명이다. | 가정 |
| ASM-03 | 일정: 12월 1일 계획 Gate, 12월 2~22일 15영업일 기본 구현, 12월 16일 배포, 12월 17~23일 5영업일 파일럿, 12월 24일·28~29일 안정화와 최종 판정. 제품 완료 12월 29일, 포트폴리오 정리 12월 30~31일. 세부 일정은 [Impl-Ops §2~3](./ai-thinking-archive-v0.9.1-impl-ops.md#2-기본-구현-계획-15영업일). | 가정 |
| ASM-04 | 새 문서는 개인 공간에 저장하고, 소유자가 확인한 뒤 팀 공간으로 공유한다(ARC-05). | 가정 (OPEN-01과 연결) |
| ASM-05 | 승인 없이 기밀·개인정보·인증정보·규제 대상 데이터를 저장하지 않는다(SEC-08). | 가정 |
| ASM-06 | GitHub OAuth는 회사 구성원임을 보증하지 않는다(AUTH-06). | 가정 |

### 13.2 미결 사항

아래 항목은 사람이 정한다. 정해지기 전까지 걸린 요구사항은 구현 기준으로 쓰지 않는다.

| ID | 질문 | 걸린 곳 |
|---|---|---|
| OPEN-01 | 팀 공간에 문서를 바로 만들 수 있는가? v0.9.0에서 Master §1.2와 Product §3.1은 “새 문서는 개인 공간”, Master §5.2 행렬과 Impl-Ops Day 5는 “팀 문서 생성 허용”으로 서로 달랐다. | AUTHZ-01, ASM-04, D5, T-11 |
| OPEN-02 | 앱 안에서 Synthesis는 무엇인가? (예: 문서 선택 후 묶어 복사) 정의가 없어서 권한 테스트 범위와 KPI K-05를 측정할 수 없다. | SRCH-05, AUTHZ-02, T-10, K-05 |
| OPEN-03 | Smart Paste는 무엇인가? Impl-Ops의 축소 목록에만 나오고 정의가 없다. 정의하거나 목록에서 뺀다. | Impl-Ops §5 |
| OPEN-04 | Spring Boot 버전. 3.4.x는 2026-12-01 기준으로 무상 지원이 끝났을 가능성이 있다(가정, 미확인). 다시 고를지 정한다. | Tech §1, D1 |
| OPEN-05 | 사내 승인을 받을 수 없으므로(F-01) 무엇으로 대신하는가? (a) 내부 접속 경로·TLS·OAuth callback (b) 비공개 Git 원격 (c) 파일럿 데이터 등급과 보관 기간 (d) 가입자 신원 확인 방법 (e) 운영자·서버·저장소 관리자 접근 권한의 승인자 (f) 파일럿 사용자를 누구로 할지. 운영 서버는 [TKIK001-D002](../../records/07.decision/TKIK001-D002.md)(`decided`)에서 lenovo-debian으로 정함. (a)는 [TKIK001-D003](../../records/07.decision/TKIK001-D003.md)·[D004](../../records/07.decision/TKIK001-D004.md)(`decided`)에서 정함 | AUTH-06, AUTH-08, SEC-01, SEC-02, SEC-06, SEC-08, DONE-03, DONE-09, D0, D11 |
| OPEN-06 | 개발·테스트 환경. 개발 PC는 Windows인데 운영 기준은 Linux 전용 기능(Rootless Podman, `flock`, symlink 차단, `ATOMIC_MOVE`)에 기댄다. 어디서 개발하고 테스트할지 정한다. [TKIK001-D002](../../records/07.decision/TKIK001-D002.md)(`decided`): 개발 dell-debian(VS Code Remote), 파일럿 운영 lenovo-debian. | OPS-01, STO-01, STO-09, T-13, D0 |
| OPEN-07 | Master 완료 기준에 없는 KPI(K-02 승인 처리 시간, K-05 팀 공유 가치)를 완료 기준에 넣을지 정한다. 지금은 참고 지표다. | DONE, K-02, K-05 |
| OPEN-08 | 보관 문서 복원의 권한과 UI 범위. AUTHZ-02에는 복원이 있지만 접근 행렬에 없고, Impl-Ops §5는 복원 UI를 축소 대상으로 둔다. | AUTHZ-01, Impl-Ops §5 |
| OPEN-09 | 웹 화면 기술. [TKIK001-D001](../../records/07.decision/TKIK001-D001.md)(`decided`): React + TypeScript SPA. D001의 영향 항목과 미해결 질문 1~5를 정한 뒤 문서를 고친다. | Tech §1, §4, ARC-07, SEC-03, SEC-05, OPS-01, D1~D10 |

## 14. 추적 표

요구사항이 어떤 테스트로 검증되고, 어떤 증거에 담기며, 어떤 완료 기준을 받치는지 보여 준다.

### 14.1 요구사항 → 테스트 → 일정

| 요구사항 | 상세 설명 | 테스트 | 구현 일차 |
|---|---|---|---|
| AUTH-01~04 | [Product §2.1](./ai-thinking-archive-v0.9.1-spec.md#21-사용자-상태), [Tech §2.1](./ai-thinking-archive-v0.9.1-metrics-tech.md#21-사용자-및-가입-상태) | T-02, T-03, T-04 | D2, D3 |
| AUTH-05 | [Tech §2.1](./ai-thinking-archive-v0.9.1-metrics-tech.md#21-사용자-및-가입-상태), [Impl-Ops §7](./ai-thinking-archive-v0.9.1-impl-ops.md#사용자-승인역할-db-유실) | T-06, T-26 | D3, D9 |
| AUTH-06, AUTH-08 | [Product §6](./ai-thinking-archive-v0.9.1-spec.md#6-신뢰보안-경계) | T-05, T-08 | D0, D11 (OPEN-05) |
| AUTH-07 | [Product §2.1](./ai-thinking-archive-v0.9.1-spec.md#21-사용자-상태) | T-03 | D3 |
| AUTHZ-01~03 | [Product §2.2](./ai-thinking-archive-v0.9.1-spec.md#22-접근-행렬), [Tech §3.1](./ai-thinking-archive-v0.9.1-metrics-tech.md#31-개인팀-필터) | T-01, T-09, T-10, T-11 | D4, D5 |
| DOC-01~03 | [Product §4](./ai-thinking-archive-v0.9.1-spec.md#4-원본과-front-matter) | T-12, T-13 | D1, D5 |
| DOC-04~07 | [Product §4](./ai-thinking-archive-v0.9.1-spec.md#4-원본과-front-matter) | T-15, T-17 | D5, D10 |
| DOC-01 | [Master §6.1](#61-저장-경로) | T-13 | D1, D10 |
| DOC-08 | [Tech §2.4](./ai-thinking-archive-v0.9.1-metrics-tech.md#24-파일과-db의-값-표기-대응-doc-08) | T-25 | D1 |
| DATA-01~05 | [Tech §2](./ai-thinking-archive-v0.9.1-metrics-tech.md#2-저장-모델-및-ddl-기준) | T-25, T-27 | D1, D9 |
| STO-01, STO-02 | [Product §5](./ai-thinking-archive-v0.9.1-spec.md#5-저장-및-복구-원칙) | T-18, T-19 | D5, D7 |
| STO-03, STO-04 | [Product §3.2](./ai-thinking-archive-v0.9.1-spec.md#32-팀-공유와-공유-해제) | T-11, T-12, T-20 | D5 |
| STO-05, STO-06 | [Product §3.3](./ai-thinking-archive-v0.9.1-spec.md#33-보관과-영구-삭제) | T-21, T-28 | D5 |
| STO-07~09 | [Product §5](./ai-thinking-archive-v0.9.1-spec.md#5-저장-및-복구-원칙) | T-22, T-23, T-34 | D7, D8, D9 |
| STO-10 | [Impl-Ops §7](./ai-thinking-archive-v0.9.1-impl-ops.md#7-백업복구-runbook) | Runbook 준수 | D18 |
| IDX-01~06 | [Impl-Ops §7](./ai-thinking-archive-v0.9.1-impl-ops.md#문서-검색-인덱스-유실) | T-23, T-24, T-25, T-28 | D9 |
| SRCH-01~03 | [Tech §3](./ai-thinking-archive-v0.9.1-metrics-tech.md#3-권한을-적용한-검색-전략) | T-10, T-29 | D6, D14 |
| SRCH-04 | [Tech §3.2](./ai-thinking-archive-v0.9.1-metrics-tech.md#32-tag-및-통합-검색) | T-29 | D14 |
| SRCH-05 | OPEN-02 | T-10 | D6 |
| SEC-01, SEC-02 | [Tech §7](./ai-thinking-archive-v0.9.1-metrics-tech.md#7-운영-기술-기준) | T-07, T-08, T-31 | D10, D11 |
| SEC-03, SEC-04 | [Tech §7](./ai-thinking-archive-v0.9.1-metrics-tech.md#7-운영-기술-기준) | T-05 | D10 |
| SEC-05 | [Tech §4](./ai-thinking-archive-v0.9.1-metrics-tech.md#4-테스트-카탈로그) | T-13, T-14, T-15 | D10 |
| SEC-06~08 | [Impl-Ops §6](./ai-thinking-archive-v0.9.1-impl-ops.md#6-배포-준비-체크리스트) | 체크리스트 | D11 (OPEN-05) |
| OPS-01, OPS-02 | [Tech §7](./ai-thinking-archive-v0.9.1-metrics-tech.md#7-운영-기술-기준) | T-31, T-33 | D11 |
| OPS-03, OPS-04 | [Impl-Ops §7](./ai-thinking-archive-v0.9.1-impl-ops.md#정상-백업) | T-16, T-34 | D8 |
| OPS-05 | [Impl-Ops §7](./ai-thinking-archive-v0.9.1-impl-ops.md#7-백업복구-runbook) | T-32, T-33, T-34 | D13, D18 |
| OPS-06 | [Tech §2.5](./ai-thinking-archive-v0.9.1-metrics-tech.md#25-db-권한-및-백업) | T-27 | D9, D13 |
| OPS-07 | [Tech §7](./ai-thinking-archive-v0.9.1-metrics-tech.md#7-운영-기술-기준) | T-18, T-19, T-34 | D9 |

자동 테스트로 확인할 수 없는 요구사항(STO-10, SEC-06~08)은 [Impl-Ops §6 체크리스트](./ai-thinking-archive-v0.9.1-impl-ops.md#6-배포-준비-체크리스트)와 Runbook으로 확인한다.

### 14.2 완료 기준 → 테스트 → 증거 → KPI

| 완료 기준 | 테스트 | 증거 | KPI |
|---|---|---|---|
| DONE-01 | — | EV-12 | — |
| DONE-02 | T-01, T-09~T-12 | EV-01 | K-06 |
| DONE-03 | — (파일럿 운영) | EV-10 | K-03, K-04 |
| DONE-04 | T-01~T-17, T-26, 결함 목록 | EV-01, EV-02, EV-08, EV-11 | K-01, K-06, K-09 |
| DONE-05 | T-29 | EV-07 | — |
| DONE-06 | T-23, T-25, T-27 | EV-02, EV-04 | K-07, K-08 |
| DONE-07 | T-24, T-26 | EV-02, EV-04 | K-07 |
| DONE-08 | T-31~T-34 | EV-05, EV-06 | K-08 |
| DONE-09 | — | OPEN-05 결정 후 정함 | — |
| DONE-10 | DONE-01~09 | EV-12 | — |

T-18~T-22(파일·DB·Git 실패 처리)는 EV-03에 담기며 DONE-04의 “Critical/High 결함 0건” 판단 근거로 쓴다. T-30(성능)은 EV-09에 담기며 완료 기준이 아닌 측정 기록이다.

## 15. v0.9.0 → v0.9.1 변경 내역

| ID | 변경 | 이유 |
|---|---|---|
| C-01 | 문서 체계, ID 체계, 연결 규칙(§0)과 추적 표(§14) 추가 | 문서 사이 연결이 문장 속 참조에만 기대고 있어 빠진 곳을 찾기 어려웠음 |
| C-02 | 실패 상태 이름을 `INDEX_DIRTY`, `GIT_DIRTY`, `RECONCILE_REQUIRED`로 통일 | Master는 `DIRTY`, Tech는 `INDEX_DIRTY`/`GIT_DIRTY`로 서로 달랐음 |
| C-03 | 파일·DB 값 표기 대응(DOC-08) 추가 | Front Matter는 소문자, DB는 대문자인데 대응 규칙이 없었음 |
| C-04 | “유형 변경 시 파일 이동” 문장 정정(STO-04, DOC-02) | 경로에 유형이 없어서 옮길 곳이 없음 |
| C-05 | 감사 이벤트 `DOCUMENT_UNSHARED` 추가(DATA-03) | 팀→개인 전환 기능은 있는데 기록할 이벤트가 없었음 |
| C-06 | 접근 행렬 정리: ADMIN의 타인 팀 문서 공유 해제를 본문(STO-03)과 맞추고, `PENDING` 행을 “가입 대기 사용자 관리” 행으로 바꿈 | 행렬과 본문이 달랐고, `PENDING` 행이 MEMBER 열과 섞여 뜻이 모호했음 |
| C-07 | 검색 Top-5 80% 기준을 Master(SRCH-04, DONE-05)에 명시 | 숫자가 파생 문서에만 있었음 |
| C-08 | Master §9의 테스트 목록을 Tech 테스트 카탈로그(T)로 합치고 Master에는 ID만 둠 | 같은 목록이 Master와 Tech에 따로 있었고 항목이 조금씩 달랐음 |
| C-09 | 증거 EV-08(입력 방어), EV-09(성능), EV-10(파일럿 사용 기록), EV-11(결함 목록), EV-12(최종 판정) 추가 | 완료 기준과 측정 항목 중 담을 증거가 없는 것이 있었음 |
| C-10 | 백업 실패 재시도 테스트 T-34 추가 | DONE-08이 요구하지만 테스트가 없었음 |
| C-11 | 사내 승인 불가(F-01)를 반영하고, v0.9.0 §13 선행 승인 5개 항목을 OPEN-05로 합침 | Sun&Moon 확인 (2026-12-01) |
| C-12 | v0.8.2 이력 링크 제거, v0.9.0을 이력으로 지정 | v0.8.2 문서가 저장소에 없어 링크가 끊겨 있었음 |
| C-13 | Master 완료 기준에 없는 KPI를 참고 지표로 표시(OPEN-07) | Master 우선 원칙에 따라 KPI가 완료 기준을 넓히지 않게 함 |
| C-14 | 팀 문서 직접 생성(OPEN-01), Synthesis 정의(OPEN-02), Smart Paste(OPEN-03), Spring Boot 버전(OPEN-04), 개발 환경(OPEN-06), 보관 복원(OPEN-08)을 미결로 표시 | 문서 안에서 서로 다르거나 정의가 없어 AI가 정할 수 없음 |
| C-15 | 웹 화면 기술을 미결(OPEN-09)로 표시하고 결정 후보 TKIK001-D001에 연결 | 화면 기술에 결정 기록이 없었음. Sun&Moon이 React + TypeScript SPA를 고름 (2026-12-01) |
| C-16 | 개발·운영 서버를 결정 후보 TKIK001-D002에 연결(OPEN-05, OPEN-06) | Sun&Moon이 개발 dell-debian, 파일럿 운영 lenovo-debian으로 정함 (2026-12-01) |
| C-17 | 외부 접속 방식(TKIK001-D003)과 HTTP 운영(TKIK001-D004) 결정 후보를 SEC-01, SEC-03, OPEN-05에 연결 | Sun&Moon이 DuckDNS·전용 포트·IP 허용 목록, 파일럿 HTTP·HTTPS 2027년으로 정함 (2026-12-01) |

## 16. 관련 문서

v0.9.1 파생 문서:

- [Product & Architecture Specification](./ai-thinking-archive-v0.9.1-spec.md)
- [Technical Specification & KPI](./ai-thinking-archive-v0.9.1-metrics-tech.md)
- [Implementation & Operations](./ai-thinking-archive-v0.9.1-impl-ops.md)
- [Executive Summary](./ai-thinking-archive-v0.9.1-summary.md)

이력 (v0.9.0, 수정하지 않음):

- [v0.9.0 Master](./ai-thinking-archive-v0.9-master.md)
- [v0.9.0 Product & Architecture](./ai-thinking-archive-v0.9-spec.md)
- [v0.9.0 Technical Specification & KPI](./ai-thinking-archive-v0.9-metrics-tech.md)
- [v0.9.0 Implementation & Operations](./ai-thinking-archive-v0.9-impl-ops.md)
- [v0.9.0 Executive Summary](./ai-thinking-archive-v0.9-summary.md)

v0.8.2 문서는 이 저장소에 없다.
