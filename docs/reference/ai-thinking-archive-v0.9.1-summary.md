---
title: "AI Thinking Archive v0.9.1 - Executive Summary"
status: draft
version: "0.9.1"
based_on: "0.9.0"
created_at: "2026-12-01"
drafted_by: mixed
description: "소유자 1명이 생각의 기록을 보관하고 고른 문서를 공개하는 v0.9.1 개인 아카이브 MVP 요약"
---

# AI Thinking Archive v0.9.1 - Executive Summary

> **한 줄 정의:** 생각이 발전하는 과정을 AI와 함께 정리한 Markdown 문서를 소유자 혼자 보관하고, Tag로 연결하며, 고른 문서만 로그인 없이 읽게 공개하는 개인 아카이브. Obsidian류 프로그램을 직접 만들어 보는 것이 목적이다.
>
> 이 문서는 요약이며 원본이 아니다. 괄호 안 ID는 [v0.9.1 Master](./ai-thinking-archive-v0.9.1-master.md)의 항목이다.

## 1. v0.9.1에서 달라지는 점

v0.9.0 대비 (상세: [Master §15](./ai-thinking-archive-v0.9.1-master.md#15-v090--v091-변경-내역)):

- 문서 5개를 요구사항 ID로 연결했다. 요구사항 → 테스트 → 증거 → 완료 기준을 [Master §14 추적 표](./ai-thinking-archive-v0.9.1-master.md#14-추적-표)에서 따라갈 수 있다.
- 문서 사이에 서로 다르던 상태 이름, 값 표기, 접근 행렬, 검색 목표를 맞췄다.
- 2026-12-01 결정으로 방향을 바꿨다. 사내 팀 파일럿이 아니라 소유자 1명의 개인 MVP다(TKIK001-D006).
  - 팀 공유는 **공개**로 바꿨다(`team` → `public`, TKIK001-D005).
  - 가입 승인, Synthesis, Smart Paste는 뺐다(TKIK001-D006).
  - 화면은 Next.js 화면 서버로 분리하고, 세션 쿠키를 쓰고, Markdown은 Next.js에서 렌더링한다(TKIK001-D007).
  - 백엔드는 Spring Boot 4.2 + Java 25 LTS를 쓴다(TKIK001-D008).
  - 접속은 DuckDNS + 전용 포트 + IP 허용 목록, HTTP다. HTTPS는 2027년 목표다(TKIK001-D003·D004).

## 2. 핵심 아키텍처

```text
Browser ── HTTP / 외부 접속(D003·D004) ── Next.js: 화면, Markdown 렌더링
                                          └─ /api/* ── Spring Boot: API, 권한 판단 (127.0.0.1)
                                                        ├─ Markdown: 문서 원본
                                                        ├─ MySQL: 검색 인덱스 + 계정 데이터
                                                        └─ 비공개 Git: 문서 이력 및 백업
외부 AI: 소유자가 직접 사용; 앱의 자동 전송 없음
```

- Markdown 문서 인덱스는 다시 만들 수 있지만, 계정·역할·감사 기록은 파일에서 다시 만들 수 없다 (ARC-02).
- 그래서 권한 DB는 별도 암호화 백업 대상이며, Re-index는 문서 인덱스만 복원한다 (OPS-06, IDX-05).
- 보관은 영구 삭제가 아니다. Git 이력에 내용이 남는다 (STO-06).

## 3. 범위

**포함:** 소유자만 GitHub OAuth 로그인, 비공개 문서 CRUD·보관, 고른 문서 공개·공개 해제, 비로그인 공개 문서 읽기, Tag 모아보기·검색, 파일 우선 저장, Git 백업, Re-index, 계정 DB 백업·복구, 비공개 유출 테스트 ([Master §3](./ai-thinking-archive-v0.9.1-master.md#3-제품-범위)).

**제외:** 팀 공유, 가입 승인, Synthesis, Smart Paste, 회사 SSO, 다중 사용자, 실시간 공동 편집, 자동 AI/RAG, 첨부파일, HA, 규제 데이터 보존·영구 삭제.

**MVP 이후:** Tag 연결 업로드 batch → Git 필요 여부 재검토 → 링크·백링크·그래프.

## 4. 12월 29일 제품 완료 기준

| 기준 | Master |
|---|---|
| 12월 17~23일 중 5영업일 사용, 실제 문서 20건 이상, 공개 문서 1건 이상 비로그인 읽기 확인 | DONE-03 |
| 소유자/비로그인 권한 테스트 통과, 비공개 문서 노출 0건 | DONE-02, DONE-04 |
| 검색 고정 20쿼리의 Top-5 포함률 80% 이상 | DONE-05 |
| Re-index 후 UUID·소유자·scope 100% 일치, 불일치 시 이전 인덱스 보존 | DONE-06, DONE-07 |
| 계정 DB 백업 복원, 새 서버 Git clone, 재기동·복구 훈련 성공 | DONE-06, DONE-08 |
| Critical/High 결함 0건 | DONE-04 |
| 접속 방식·Git 원격·데이터 등급·보관 기간 소유자 확인 기록 | DONE-09 |

목표에 못 미치면 완료로 표시하지 않고 `Alpha` 상태를 유지한다. 충족하면 `MVP`다 (DONE-10).

## 5. 포트폴리오 제출 (12월 30~31일)

최종 제출본은 문제 정의, 제품·기술 설계, 결정 기록, 구현 일정, 테스트·사용 결과, 복구 검증, 알려진 제한을 한 흐름으로 보여 준다. 화면이나 기능은 실제 구현 여부를 구분해 설명하고, 실제 도메인·포트·IP, 비밀값, 비공개 문서 내용은 제거하거나 합성 자료로 대체한다 ([Impl-Ops §4](./ai-thinking-archive-v0.9.1-impl-ops.md#4-포트폴리오-제출-패키지-12월-3031일)).

## 6. 문서 안내

| 알고 싶은 것 | 문서 |
|---|---|
| 요구사항, 완료 기준, 미결 사항, 추적 표 | [Master](./ai-thinking-archive-v0.9.1-master.md) |
| 사용자 흐름 (로그인, 공개, 보관) | [Product & Architecture](./ai-thinking-archive-v0.9.1-spec.md) |
| DDL, 테스트 카탈로그, KPI | [Technical Specification & KPI](./ai-thinking-archive-v0.9.1-metrics-tech.md) |
| 일정, 체크리스트, Runbook, 증거 목록 | [Implementation & Operations](./ai-thinking-archive-v0.9.1-impl-ops.md) |
| 왜 그렇게 정했는가 | [결정 기록 TKIK001-D001~D008](../../records/07.decision/) |

모두 Draft이며, 공개되어도 되는 데이터만 넣는다 (SEC-08).
