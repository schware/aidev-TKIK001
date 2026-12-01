---
title: "AI Thinking Archive v0.9.1 - Executive Summary"
status: draft
version: "0.9.1"
based_on: "0.9.0"
created_at: "2026-12-01"
drafted_by: mixed
description: "개인 공간과 관리자 승인 기반 팀 공유를 포함한 v0.9.1 사내 파일럿 요약"
---

# AI Thinking Archive v0.9.1 - Executive Summary

> **한 줄 정의:** GitHub OAuth로 가입하고 ADMIN 승인을 받은 구성원이 개인 Markdown 지식을 보관하며, 선택한 문서만 한 팀에 공유하는 내부 Knowledge Archive.
>
> 이 문서는 요약이며 원본이 아니다. 괄호 안 ID는 [v0.9.1 Master](./ai-thinking-archive-v0.9.1-master.md)의 항목이다.

## 1. v0.9.1에서 달라지는 점

v0.9.0 대비 (상세: [Master §15](./ai-thinking-archive-v0.9.1-master.md#15-v090--v091-변경-내역)):

- 문서 5개를 요구사항 ID로 연결했다. 요구사항 → 테스트 → 증거 → 완료 기준을 [Master §14 추적 표](./ai-thinking-archive-v0.9.1-master.md#14-추적-표)에서 따라갈 수 있다.
- 문서 사이에 서로 다르던 상태 이름, 값 표기, 접근 행렬, 검색 목표를 맞췄다.
- 사내 승인을 받을 수 없다는 사실(F-01)을 반영했다. 대신할 조건은 아직 정하지 않았다(OPEN-05).
- 사람이 정해야 할 미결 사항 9개를 [Master §13.2](./ai-thinking-archive-v0.9.1-master.md#132-미결-사항)에 모았다.

v0.8 계열 대비 제품 변화:

- 단일 사용자용에서 **개인 공간 + 명시적 팀 공유**를 지원하는 사내 파일럿으로 확장 (ARC-05)
- 자기 가입은 허용하지만 신규 계정은 `PENDING`; ADMIN 승인 전에는 데이터 접근 불가 (AUTH-02)
- 최초 ADMIN은 `BOOTSTRAP_ADMIN_GITHUB_ID`로 지정하며, 기본 비밀번호나 첫 가입자 자동 승격은 없음 (AUTH-05)
- 개인 문서는 소유자만 접근하고, 팀 문서는 활성 구성원이 공유 범위에 따라 접근 (AUTHZ-01)

## 2. 핵심 아키텍처

```text
Browser ── HTTPS / 내부 접속 경로 ── Spring Boot
                                    ├─ Markdown: 문서 원본
                                    ├─ MySQL: 검색 인덱스 + 계정/승인 권한 데이터
                                    └─ 비공개 Git: 문서 이력 및 백업
외부 AI: 사용자가 허용된 도구에서 수동 사용; 앱의 자동 전송 없음
```

- Markdown 문서 인덱스는 다시 만들 수 있지만, 가입 승인·역할·감사 기록은 파일에서 다시 만들 수 없다 (ARC-02).
- 그래서 권한 DB는 별도 암호화 백업 대상이며, Re-index는 문서 인덱스만 복원한다 (OPS-06, IDX-05).
- 운영자가 파일에 접근할 수 있다는 사실과 보관의 의미를 사용자에게 고지한다. 영구 삭제는 보장하지 않는다 (SEC-07, STO-06).

## 3. 범위

**포함:** OAuth 자기 가입과 ADMIN 승인, MEMBER/ADMIN 권한, 개인 CRUD, 개인→팀 명시적 공유, scope 기반 검색·Tag, 파일 우선 저장, Git 백업, Re-index, 계정 상태 백업·복구, 권한 유출 테스트 ([Master §3](./ai-thinking-archive-v0.9.1-master.md#3-제품-범위)).

**제외:** 회사 SSO, 자동 조직 동기화, 다중 팀/회사, 공개 링크, 실시간 공동 편집, 자동 AI/RAG, 첨부파일, HA, 규제 데이터 보존·영구 삭제.

## 4. 12월 29일 제품 완료 기준

| 기준 | Master |
|---|---|
| 12월 17~23일 중 5영업일 파일럿, ADMIN 승인 사용자 2명 이상, 실제 문서 20건 이상 | DONE-03 |
| 개인 공간·팀 공유·가입 대기 권한 테스트 통과, 비인가 데이터 노출 0건 | DONE-02, DONE-04 |
| 검색 고정 20쿼리의 Top-5 포함률 80% 이상 | DONE-05 |
| Re-index 후 UUID·소유자·scope 100% 일치, 불일치 시 이전 인덱스 보존 | DONE-06, DONE-07 |
| 사용자 승인/역할 DB 백업 복원, 새 서버 Git clone, 재기동·복구 훈련 성공 | DONE-06, DONE-08 |
| Critical/High 결함 0건 | DONE-04 |
| 접속·저장소·데이터 등급 승인 — 사내 승인 불가, 대체 조건 미결 | DONE-09 (OPEN-05) |

목표에 못 미치면 완료로 표시하지 않고 `Internal Alpha` 상태를 유지한다 (DONE-10).

## 5. 포트폴리오 제출 (12월 30~31일)

최종 제출본은 문제 정의, 제품·기술 설계, 구현 일정, 테스트/파일럿 결과, 복구 검증, 알려진 제한을 한 흐름으로 보여 준다. 화면이나 기능은 실제 구현 여부를 구분해 설명하고, 회사·사용자 식별정보, 내부 URL, 비밀값, 실제 문서 내용은 제거하거나 합성 자료로 대체한다 ([Impl-Ops §4](./ai-thinking-archive-v0.9.1-impl-ops.md#4-포트폴리오-제출-패키지-12월-3031일)).

## 6. 문서 안내

| 알고 싶은 것 | 문서 |
|---|---|
| 요구사항, 완료 기준, 미결 사항, 추적 표 | [Master](./ai-thinking-archive-v0.9.1-master.md) |
| 사용자 흐름 (가입, 공유, 보관) | [Product & Architecture](./ai-thinking-archive-v0.9.1-spec.md) |
| DDL, 테스트 카탈로그, KPI | [Technical Specification & KPI](./ai-thinking-archive-v0.9.1-metrics-tech.md) |
| 일정, 체크리스트, Runbook, 증거 목록 | [Implementation & Operations](./ai-thinking-archive-v0.9.1-impl-ops.md) |

모두 Draft이며, 데이터 등급이 정해지기 전에는 민감 데이터를 파일럿에 넣지 않는다 (SEC-08).
