---
title: "AI Thinking Archive v0.9.1 - Product & Architecture Specification"
status: draft
version: "0.9.1"
based_on: "0.9.0"
created_at: "2026-12-01"
drafted_by: mixed
description: "소유자 1명의 비공개 문서와 고른 문서의 공개를 사용자 흐름으로 설명하는 v0.9.1 제품·아키텍처 명세"
---

# AI Thinking Archive v0.9.1 - Product & Architecture Specification

> 본 문서는 [v0.9.1 Master](./ai-thinking-archive-v0.9.1-master.md)의 파생 문서다. 요구사항은 Master에서만 정의하고, 이 문서는 사용자 흐름으로 설명한다. 각 항목의 괄호 안 ID는 Master의 요구사항이다. 충돌 시 Master를 우선한다.
>
> 2026-12-01에 TKIK001-D005~D007(공개 문서, 개인 MVP 범위, Next.js 화면 서버)에 맞춰 고쳤다.

## 1. 제품 정의

생각이 발전하는 과정을 AI와 함께 쓰고 정리한 Markdown 문서를 올려 두는 소유자 1명의 개인 아카이브다. md 파일을 모아 Tag와 링크로 연결해 보여 주는 프로그램(Obsidian류)을 직접 만들어 보는 것이 핵심이다([Master §1](./ai-thinking-archive-v0.9.1-master.md#1-v091-방향)).

- 로그인은 소유자만 한다. GitHub OAuth를 쓰고, 소유자가 아닌 계정은 거부한다(AUTH-02).
- 새 문서는 비공개다. 소유자가 고른 문서만 공개하고, 공개 문서는 로그인하지 않은 사람도 읽을 수 있다(ARC-05, AUTHZ-03).
- 문서는 Front Matter의 Tag로 연결하고, Tag로 모아 보고 검색한다(SRCH-01~03).
- 외부 AI로 글을 쓰고 정리하는 일은 소유자가 직접 한다. 앱은 문서를 외부 AI로 전송하지 않는다(SRCH-05).
- 화면은 Next.js 화면 서버, 데이터는 Spring Boot API가 맡는다(ARC-08, ARC-09).

## 2. 사용자 및 권한

### 2.1 사용자 상태

```text
GitHub OAuth 로그인
      │
      ├─ GitHub ID = 소유자 ──▶ ACTIVE (ADMIN) ── 운영 절차 ──▶ DISABLED
      │
      └─ 그 밖의 계정 ──▶ 로그인 거부 (계정을 만들지 않음)
```

- 소유자는 최초 설치 때 `BOOTSTRAP_ADMIN_GITHUB_ID`로 만든다(AUTH-05).
- 로그인은 서버 세션 쿠키로 유지한다. 기존 세션도 요청마다 계정 상태를 다시 확인한다(AUTH-04).
- `ACTIVE` ADMIN이 없는 복구 상황은 자동 승격하지 않고 제한된 오프라인 복구 절차로만 처리한다(AUTH-05, [Impl-Ops §7](./ai-thinking-archive-v0.9.1-impl-ops.md#계정-db-유실)).
- 자기 가입, 승인 대기(`PENDING`), 거부(`REJECTED`)는 없다(TKIK001-D006).

### 2.2 접근 행렬

접근 행렬의 원본은 [Master §5.2](./ai-thinking-archive-v0.9.1-master.md#52-접근-행렬-authz-01)(AUTHZ-01)다. 사용자 입장에서 요약하면 다음과 같다.

| 리소스/기능 | 비로그인 방문자 | 소유자 |
|---|---|---|
| 공개 문서 | 읽기 | 읽기·수정·보관·공개 해제 |
| 비공개 문서 | 없는 것처럼 보임 (404) | 읽기·수정·보관·공개 |
| 공개 문서 목록, Tag 모아보기, 검색 | 공개 문서만 ([TKIK001-D024](../../records/07.decision/TKIK001-D024.md)) | 전체 문서 대상 |
| 보관 문서 복원 | 거부 | CLI Runbook으로만 |
| Re-index 및 시스템 운영 | 거부 | 허용 |

권한은 화면 노출 여부가 아니라 Spring Boot의 모든 서버 측 요청에서 확인한다. UUID를 알고 있어도 권한이 생기지 않는다(AUTHZ-02). Next.js는 API가 준 결과만 보여 준다(ARC-08).

## 3. 문서 흐름

### 3.1 생성

1. 로그인한 소유자가 화면에서 내용을 입력한다. 편집 미리보기는 Next.js가 렌더링한다(ARC-09).
2. Spring Boot가 `uuid`, `owner_id`, `scope=private`, 생성·갱신 시각을 설정한다(DOC-03).
3. Front Matter를 안전하게 파싱·검증하고 Markdown 원본을 확정한다(STO-01, DOC-06).
4. 문서 검색 인덱스와 감사 이벤트를 저장한다. 실패하면 파일은 남기고 `INDEX_DIRTY`로 알린다(STO-02).
5. Git 커밋 결과를 저장 결과와 별도로 알린다. 실패하면 `GIT_DIRTY`로 알린다(STO-02).

### 3.2 공개와 공개 해제

공개(비공개→공개):

1. 소유자가 공개 동작을 선택하고 확인한다(STO-03).
2. 서버가 소유자·활성 계정·문서 버전을 다시 확인한다(AUTHZ-02, STO-07).
3. 파일을 `private/{githubId}/`에서 `public/`으로 이동하고 Front Matter `scope`를 `public`으로 갱신한다(STO-04).
4. DB 인덱스를 갱신하고 `DOCUMENT_PUBLISHED` 감사 이벤트를 기록한다(DATA-03).
5. 이동이나 DB 반영이 실패하면 원복을 시도한다. 원복도 실패하면 `RECONCILE_REQUIRED`를 관리 상태에 노출한다(STO-04).

공개 해제(공개→비공개)는 소유자가 같은 순서를 반대 방향으로 수행하고 `DOCUMENT_UNPUBLISHED`를 기록한다. 파일은 `private/{githubId}/`로 돌아간다.

유형 변경은 파일을 옮기지 않는 일반 수정이다(STO-04).

공개는 문서가 인터넷에서(등록 IP 안에서) 로그인 없이 읽힐 수 있게 됨을 뜻한다. 그래서 공개되어도 되는 데이터만 넣는다(SEC-08).

### 3.3 보관과 영구 삭제

- 보관은 활성 공간에서 `.archive/`로 파일을 이동하고 검색 인덱스에서 제거하는 논리적 삭제다(STO-05).
- 보관된 문서는 목록·검색·Tag·Re-index·공개 읽기에 나오지 않는다(STO-06, IDX-02).
- 보관은 Git 이력의 내용까지 지우지 않는다. 영구 삭제나 규제 데이터 보존 보장은 v0.9.1 범위가 아니다(STO-06).
- 보관 문서 복원은 소유자가 CLI Runbook으로 한다. 화면은 없다([Impl-Ops §7](./ai-thinking-archive-v0.9.1-impl-ops.md#보관-문서-복원)).

## 4. 원본과 Front Matter

### 경로

```text
contents/
├── private/{githubId}/{yyyyMMdd}-{uuid}.md
├── public/{yyyyMMdd}-{uuid}.md
└── .archive/                 # 보관, Re-index 제외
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

- 파일명은 전체 UUID를 포함해 바꾸지 않는다. 공개 범위가 바뀌면 디렉터리만 바뀌고 UUID는 유지한다(DOC-02). 공개 문서 주소는 `/p/{slug}-{id}`다([TKIK001-D016](../../records/07.decision/TKIK001-D016.md), OPEN-10(a) 해결).
- `uuid`, `scope`, `owner_id`, `created_at`은 서버 소유 값이다. `keywords`가 Tag다(DOC-03).
- 유형, 제목, 요약 제한은 DOC-04, Tag 규칙은 DOC-05, 크기와 YAML 제한은 DOC-06, 시각은 DOC-07을 따른다.
- 파일은 소문자 값(`private`, `public`, `decision`), DB는 대문자 값(`PRIVATE`, `PUBLIC`, `DECISION`)을 쓴다(DOC-08).

## 5. 저장 및 복구 원칙

- Markdown 파일이 문서의 원본이며, MySQL의 문서 검색 인덱스는 다시 만들 수 있다(ARC-01, DATA-05).
- 계정, 역할, 감사 이력은 MySQL의 권한 데이터이며 파일에서 복구할 수 없다. 별도 암호화 DB 백업이 필요하다(ARC-02, OPS-06).
- 파일 확정 후 인덱스 반영이 실패해도 파일을 지우지 않고 `INDEX_DIRTY`를 표시한다. Git 커밋 실패는 `GIT_DIRTY`와 복구 안내를 제공한다(STO-02).
- Re-index는 전체 파일을 먼저 검증하고 DB와 대조한 뒤 문서 인덱스만 교체한다. 불일치가 있으면 이전 인덱스를 유지한다. `owner_id`가 소유자와 다른 파일은 검증 실패다(IDX-01~06).
- 같은 문서의 동시 수정(STO-07), Re-index와 파일 변경(STO-08), 앱 Commit과 백업 Push(STO-09)를 각각 잠금으로 보호한다.

## 6. 신뢰·보안 경계

- 외부에는 전용 포트 하나만 열고 등록 IP만 허용한다. 그 포트는 Next.js로 이어지고, Spring Boot·MySQL은 `127.0.0.1`에만 바인딩한다(SEC-01, TKIK001-D003·D007).
- 통신은 HTTP다. HTTPS는 2027년 목표다(SEC-03, TKIK001-D004). 같은 허용 IP를 쓰는 사람의 엿보기는 막지 못하므로 공개되어도 되는 데이터만 넣는다(SEC-08).
- 로그인은 소유자만 한다(AUTH-02, SEC-02).
- Git 원격은 비공개 저장소만 허용한다. 코드·이미지·Git에 DB/OAuth/Git 비밀값을 넣지 않는다(SEC-06).
- 서버·DB·Git 운영자는 소유자 본인이다(SEC-07).

## 7. 제외 범위와 수용 기준

### 제외

[Master §3 명시적 제외](./ai-thinking-archive-v0.9.1-master.md#명시적-제외)를 따른다. 팀 공유, 가입 승인, Synthesis, Smart Paste는 MVP에서 뺐다(TKIK001-D006).

### 수용 기준

| 수용 기준 | 요구사항 | 테스트 |
|---|---|---|
| 소유자가 아닌 GitHub 계정은 로그인할 수 없고 계정이 만들어지지 않는다. | AUTH-02 | T-02 |
| 비공개 문서는 비로그인 요청의 UUID 조회·목록·검색·Tag에서 드러나지 않는다. | AUTHZ-02, AUTHZ-03, SRCH-01, SRCH-02 | T-07, T-09, T-10 |
| 소유자가 공개한 문서만 로그인 없는 브라우저에서 읽히고, 읽기 외 동작은 거부된다. | ARC-05, STO-03, AUTHZ-03 | T-11, T-12 |
| Markdown 렌더링 결과에서 스크립트와 위험한 URL이 제거된다. | SEC-05, ARC-09 | T-14 |
| Re-index는 문서 UUID·소유자·범위를 복구하되 계정 권한을 바꾸지 않는다. | IDX-04, IDX-05 | T-25 |
| 접속 방식, 데이터 등급, Git 원격, 보관 기간을 소유자가 확인하고 기록한다. | DONE-09 | EV-13 |

테스트의 상세는 [Tech §4](./ai-thinking-archive-v0.9.1-metrics-tech.md#4-테스트-카탈로그)에 있다.

## 8. 관련 문서

- [v0.9.1 Master](./ai-thinking-archive-v0.9.1-master.md)
- [v0.9.1 Technical Specification & KPI](./ai-thinking-archive-v0.9.1-metrics-tech.md)
- [v0.9.1 Implementation & Operations](./ai-thinking-archive-v0.9.1-impl-ops.md)
- [v0.9.1 Executive Summary](./ai-thinking-archive-v0.9.1-summary.md)
