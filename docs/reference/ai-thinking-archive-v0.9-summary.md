---
title: "AI Thinking Archive v0.9 - Executive Summary"
status: draft
version: "0.9.0"
created_at: "2026-12-01"
description: "개인 공간과 관리자 승인 기반 팀 공유를 포함한 v0.9 사내 파일럿 요약"
---

# AI Thinking Archive v0.9 - Executive Summary

> **한 줄 정의:** GitHub OAuth로 가입하고 ADMIN 승인을 받은 구성원이 개인 Markdown 지식을 보관하며, 선택한 문서만 한 팀에 공유하는 내부 Knowledge Archive.

## 1. v0.9에서 달라지는 점

- 단일 사용자용에서 **개인 공간 + 명시적 팀 공유**를 지원하는 사내 파일럿으로 확장
- 자기 가입은 허용하지만 신규 계정은 `PENDING`; ADMIN 승인 전에는 데이터 접근 불가
- 최초 ADMIN은 `BOOTSTRAP_ADMIN_GITHUB_ID`로 지정하며, 기본 비밀번호나 첫 가입자 자동 승격은 없음
- 개인 문서는 소유자만 접근하고, 팀 문서는 활성 구성원이 공유 범위에 따라 접근
- 15영업일 기본 구현에 달력상 안정화 여유를 더해 **12월 29일 제품 완료**를 목표로 함
- **12월 30~31일** 포트폴리오 제출 문서와 검증 증거를 정리하며, 구현·검증 사실을 과장하지 않음

## 2. 핵심 아키텍처

```text
Browser ── 사내 VPN / HTTPS ── Spring Boot
                               ├─ Markdown: 문서 원본
                               ├─ MySQL: 검색 인덱스 + 계정/승인 권한 데이터
                               └─ 비공개 Git: 문서 이력 및 백업
외부 AI: 사용자가 회사 승인 도구에서 수동 사용; 앱의 자동 전송 없음
```

- Markdown 문서 인덱스는 재생성할 수 있지만, 가입 승인·역할·감사 기록은 파일에서 재구성할 수 없다.
- 따라서 권한 DB는 별도 암호화 백업 대상이며, Re-index는 문서 인덱스만 복원한다.
- 관리자가 운영 권한으로 파일에 접근할 수 있다는 사실과 Archive 보관은 사용자에게 고지한다. v0.9는 영구 삭제를 보장하지 않는다.

## 3. v0.9 범위

**포함:** OAuth 자기 가입과 ADMIN 승인, MEMBER/ADMIN 권한, 개인 CRUD, 개인→팀 명시적 공유, scope 기반 검색·Tag, 파일 우선 저장, Git 백업, Re-index, 계정 상태 백업·복구 및 권한 유출 테스트.

**제외:** 회사 SSO, 자동 조직 동기화, 다중 팀/회사, 공개 링크, 실시간 공동 편집, 자동 AI/RAG, 첨부파일, HA, 규제 데이터 보존·영구 삭제.

## 4. 12월 29일 제품 완료 기준

- 12월 17~23일 중 5영업일 파일럿, ADMIN 승인 사용자 2명 이상, 실제 문서 20건 이상
- 개인 공간·팀 공유·가입 대기 권한 테스트 통과, 비인가 데이터 노출 0건
- 검색 고정 20쿼리의 Top-5 포함률 80% 이상
- 문서 인덱스 Re-index 후 UUID·소유자·scope 100% 일치; 불일치 시 이전 인덱스 보존
- 사용자 승인/역할 DB 백업 복원, 새 서버 Git clone, 재기동·복구 훈련 성공
- Critical/High 결함 0건, 사내 접속·저장소·데이터 등급 승인 완료

목표 미달 시 완료로 표시하지 않고 `Internal Alpha` 상태를 유지한다.

## 5. 포트폴리오 제출 (12월 30~31일)

최종 제출본은 문제 정의, 제품·기술 설계, 구현 일정, 테스트/파일럿 결과, 복구 검증, 알려진 제한을 한 흐름으로 보여준다. 화면이나 기능은 실제 구현 여부를 구분해 설명하고, 회사·사용자 식별정보, 내부 URL, 비밀값, 실제 문서 내용은 제거하거나 합성 자료로 대체한다.

## 6. 문서 우선순위

제품·기술 결정은 [v0.9 Master](./ai-thinking-archive-v0.9-master.md)가 단일 기준이다. 상세는 [Product & Architecture](./ai-thinking-archive-v0.9-spec.md), [Technical Specification & KPI](./ai-thinking-archive-v0.9-metrics-tech.md), [Implementation & Operations](./ai-thinking-archive-v0.9-impl-ops.md)를 참조한다. 모두 Draft이며 회사 정책 확인 전에는 민감 데이터를 파일럿에 넣지 않는다.
