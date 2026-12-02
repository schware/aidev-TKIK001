---
title: "AI Thinking Archive v0.9.1 - Implementation & Operations Plan"
status: draft
version: "0.9.1"
based_on: "0.9.0"
created_at: "2026-12-01"
drafted_by: mixed
description: "소유자 1명 개인 아카이브 MVP의 구현 일정, 검증 게이트, 운영 Runbook, 증거 목록 및 포트폴리오 제출 계획"
---

# AI Thinking Archive v0.9.1 - Implementation & Operations Plan

> 본 문서는 [v0.9.1 Master](./ai-thinking-archive-v0.9.1-master.md)의 실행·운영 파생 문서다. 요구사항은 Master에서만 정의한다. 이 문서는 일정(D), Cut-line, 배포 체크리스트, Runbook, 증거 목록(EV)의 원본이다. 테스트(T)는 [Tech §4](./ai-thinking-archive-v0.9.1-metrics-tech.md#4-테스트-카탈로그)에 있다. 충돌 시 Master를 우선한다.
>
> 전제: 1인 개발자이고 코딩은 AI에 요청한다(ASM-02). 15영업일 기본 구현과 달력상 안정화 여유를 둔다(ASM-03). 사용자는 소유자 1명이다(ASM-01). 제품 완료 목표는 2026년 12월 29일, 포트폴리오 문서 패키지는 12월 30~31일이다(DONE-01).
>
> 2026-12-01에 TKIK001-D005~D008에 맞춰 일정을 다시 배치했다. 가입 승인·팀·Synthesis 작업을 빼고 Next.js 화면 작업을 넣었다.

## 1. 개발 전 Gate (D0, 12/1)

코드 작성 전에 다음 항목을 확인한다.

| 항목 | 요구사항 | 상태 |
|---|---|---|
| GitHub OAuth 앱과 callback URL, 소유자의 `BOOTSTRAP_ADMIN_GITHUB_ID` | AUTH-02, AUTH-05, AUTH-08 | callback URL은 DuckDNS 도메인 + 전용 포트, HTTP (TKIK001-D003·D004) |
| 외부 접속: DuckDNS 도메인 + 전용 포트 + IP 허용 목록, HTTP | SEC-01, AUTH-08 | TKIK001-D003·D004로 정함. Reverse Proxy(nginx)·IP 허용 목록 위치(nginx)·갱신 절차(Runbook)는 [TKIK001-D031](../../records/07.decision/TKIK001-D031.md) |
| 화면 구조: Next.js 화면 서버, 세션 쿠키, Next.js 렌더링 | ARC-08, ARC-09 | TKIK001-D007로 정함 |
| Spring Boot 4.2 + Java 25 LTS | — | TKIK001-D008로 정함. D1에 spring.io에서 재확인 |
| 개발·테스트 환경: 개발 dell-debian, 운영 lenovo-debian | OPS-01, STO-01, STO-09 | TKIK001-D002로 정함. 운영 설치 방식·경로는 [TKIK001-D032](../../records/07.decision/TKIK001-D032.md), 절차는 `docs/deploy/lenovo-debian.md` |
| 데이터 등급: 공개되어도 되는 데이터 | SEC-08 | 정함. 보관 기간은 OPEN-05(c) (D11 전) |
| 비공개 Git 원격과 자격 증명 보관 방법 | SEC-06 | OPEN-05(b) (D8 전) |
| 공개 목록 페이지, 비로그인 Tag·검색 — 해결: 둘 다 연다 ([TKIK001-D024](../../records/07.decision/TKIK001-D024.md)). URL 형식은 [TKIK001-D016](../../records/07.decision/TKIK001-D016.md) | AUTHZ-01, SRCH-01 | OPEN-10 해결 |

## 2. 기본 구현 계획 (15영업일)

### Week 1 — 기반, 로그인, 권한, 문서와 화면

| 일 | 작업 | 요구사항 | 완료 조건 (테스트) |
|---|---|---|---|
| D1 (12/2) | Spring Boot 4.2 프로젝트, DB migration, 사용자·문서 모델, 값 표기 변환. Next.js 프로젝트와 `/api` 전달 | DATA-01~04, DOC-08, ARC-08 | 빈 DB에서 migration·기동, Next.js 경유 API 호출 성공 (T-35 기본) |
| D2 (12/3) | GitHub OAuth 로그인(소유자만), bootstrap ADMIN, 세션 쿠키·CSRF 헤더, 요청마다 상태 재검증 | AUTH-01, AUTH-02, AUTH-04, AUTH-05, AUTH-08, SEC-03 | 소유자 외 로그인 거부, 자동 승격 없음 (T-02, T-03, T-05, T-06) |
| D3 (12/4) | 서버 인가: 소유자/비로그인 접근 행렬, 공개 문서 읽기 API | AUTHZ-01~03 | 비로그인 차단, 비공개 UUID 404 (T-01, T-07, T-09) |
| D4 (12/7) | 문서 생성·수정·보관 API, File-first 저장, Front Matter 검증 | STO-01, STO-05, STO-06, DOC-01~07 | 기본 비공개, 입력 검증, 보관 제외 (T-15, T-17, T-21, T-28) |
| D5 (12/8) | 공개·공개 해제(경로 이동), Next.js 화면: 문서 목록·상세·편집, Markdown 렌더링·미리보기 | STO-03, STO-04, ARC-09 | 공개 확인 동작, 비로그인 쓰기 거부, 렌더링 정제 (T-11, T-12, T-14, T-20) |

**Week 1 Exit Gate:** 권한 검증을 우회하는 API·화면이 없어야 한다(DONE-02). 비로그인 요청이 비공개 문서에 닿을 수 있으면 검색과 배포 작업으로 넘어가지 않는다.

### Week 2 — Tag·검색, Git, 복구, 보안

| 일 | 작업 | 요구사항 | 완료 조건 (테스트) |
|---|---|---|---|
| D6 (12/9) | Tag 모아보기·Tag 검색·제목/요약 검색 API와 화면, 공개 문서 페이지 | SRCH-01~03 | 비로그인 응답에 비공개 문서 흔적 없음 (T-10) — 범위는 OPEN-10 |
| D7 (12/10) | File-first 실패 처리, 문서별 잠금, 버전 충돌 검출 | STO-02, STO-07 | `INDEX_DIRTY`와 `GIT_DIRTY`가 서로 다른 상태로 표시됨 (T-18, T-19, T-22) |
| D8 (12/11) | 저장마다 Git commit(관리 경로만, 고정 메시지), `git` 명령 안전 실행, commit 실패 처리·`GIT_DIRTY` 상태 API. 원격·Push·Timer 없음([TKIK001-D027](../../records/07.decision/TKIK001-D027.md), [TKIK001-D028](../../records/07.decision/TKIK001-D028.md)) | STO-01, OPS-03, OPS-07 | commit 실패가 저장 성공에 가려지지 않음, 명령 주입·타임아웃 방어 (T-16, T-19) |
| D9 (12/14) | Re-index(소유자 버튼, 파일 기준 교체), 관리 상태 화면, 감사 이벤트 확인. 계정 DB 백업 없음([TKIK001-D029](../../records/07.decision/TKIK001-D029.md)) | IDX-01~06, DATA-03, OPS-07, AUTH-05 | 잘못된 입력/실패 시 인덱스 유지, 파일 없는 색인 정리, 소유자 계정 불변 (T-23~T-26) |
| D10 (12/15) | 보안 회귀 테스트와 코드 검토 | SEC-02~05, DOC-04~06, ARC-08 | 권한·IDOR·XSS·YAML·경로·Git·전달 헤더 테스트 전부 통과 (T-05, T-07, T-08, T-13~T-17, T-35) |

**Week 2 Exit Gate:** 모든 읽기·검색 경로에 owner/scope 필터가 적용되어야 한다(SRCH-01). Re-index는 문서의 소유자·범위를 복원하되 소유자 계정을 바꾸지 않아야 한다(IDX-04).

### Week 3 — 배포 및 실사용 시작

| 일 | 작업 | 요구사항 | 완료 조건 (테스트·증거) |
|---|---|---|---|
| D11 (12/16) | Docker Compose 배포(nginx, Next.js, Spring Boot, MySQL), DB 준비 확인(`healthcheck`), nginx IP 허용 목록 설정([TKIK001-D031](../../records/07.decision/TKIK001-D031.md)). 운영 서버에서 nginx 접근 로그의 IP가 실제 접속 IP인지 확인한다(Docker gateway 주소면 허용 목록이 무의미하다). lenovo-debian 설치 방식·경로는 [TKIK001-D032](../../records/07.decision/TKIK001-D032.md), 절차는 `docs/deploy/lenovo-debian.md` | OPS-01, OPS-02, SEC-01 | 재기동 후 정상, 미등록 IP 차단, Next.js·Spring Boot·MySQL 직접 접근 불가 (T-31, T-33) |
| D12 (12/17) | 사용 1일차: 실제 문서로 권한과 화면 검증, 문서 1건 공개 후 비로그인 브라우저로 확인 | DONE-03 | [Product §7](./ai-thinking-archive-v0.9.1-spec.md#수용-기준) Acceptance 시나리오 통과, EV-10 기록 시작 |
| D13 (12/18) | 사용 2일차, 격리 환경에서 계정 DB 백업 복원 훈련 | OPS-05, OPS-06 | 소유자 계정·역할 보존, 검증 전 로그인 차단 (T-27) |
| D14 (12/21) | 사용 3일차, 검색 측정 | SRCH-04 | 고정 검색 데이터셋 결과 기록 (T-29, EV-07) |
| D15 (12/22) | 사용 4일차, 결함 수정 및 회귀 테스트 | DONE-04 | Critical/High 결함 0건 또는 차단 사유 기록 (EV-11) |

**Week 3 Exit Gate:** 사용량 목표만으로 완료 판정하지 않는다. 권한 경계·백업·복구·소유자 확인 중 하나라도 미충족이면 공개 문서를 늘리지 않는다(DONE-02, DONE-06, DONE-08, DONE-09).

## 3. 달력상 마무리 일정 (12월 23~29일)

15영업일 기본 구현과 별도로 사용 5일째와 최종 안정화 여유를 둔다. 사용일은 배포일이 아닌 실제 운영일로 센다.

| 일 | 작업 | 완료 조건 | 완료 기준 |
|---|---|---|---|
| D16 (12/23) | 사용 5일차, 사용 지표 확정 | 5영업일 사용, 문서 20건 이상, 공개 문서 1건 이상 비로그인 읽기 확인 (EV-10) | DONE-03 |
| D17 (12/24) | 남은 결함 수정, 보안·권한 회귀 테스트 | Critical/High 0건, 전체 필수 테스트 결과 기록 (EV-01~EV-04, EV-08, EV-11) | DONE-02, DONE-04 |
| D18 (12/28) | Runbook·테스트 증거·소유자 확인 기록 정리, 최종 리허설 | 증거가 완료 기준을 뒷받침하고 남은 미결 항목이 기록됨 (T-32~T-34, EV-05, EV-06, EV-13) | DONE-05~09 |
| D19 (12/29) | 최종 판정 및 범위 동결 | Master 완료 기준 충족 시 `MVP`, 아니면 `Alpha`와 차단 항목 명시 (EV-12) | DONE-01, DONE-10 |

사용 5영업일은 12월 17~23일(12/17, 12/18, 12/21, 12/22, 12/23)로 계획한다. 달력상 일정이 바뀌면 실제 5영업일을 확보하고 12월 29일 안에서 조정한다.

## 4. 포트폴리오 제출 패키지 (12월 30~31일)

제품 완료 판정과 구분하여, 제출 자료를 읽는 사람이 문제·설계·검증 결과를 따라갈 수 있도록 정리한다.

- Executive Summary와 문제 정의, v0.9.1 범위 및 제외 범위, MVP 이후 목표(Tag 연결 batch, 링크·백링크·그래프)
- Master, Product & Architecture, Technical Specification & KPI, Implementation & Operations의 최종본과 결정 기록(TKIK001-D001~D008)
- 시스템 구성도(Next.js ↔ Spring Boot), 주요 데이터 흐름, 비공개·공개·복구 흐름
- 구현 상태를 정확히 구분한 화면 캡처 또는 데모 자료
- 테스트와 사용 결과 요약(EV-01~EV-11), 검색 측정(EV-07), 복구 훈련 증거(EV-05, EV-06), 알려진 제한("HTTP 운영, HTTPS는 2027년 목표" 포함)과 후속 과제
- 제출 전 비밀값, OAuth ID, 실제 도메인·포트·IP, 민감한 로그와 비공개 문서 내용을 제거하거나 합성 데이터로 교체

구현되지 않은 항목은 구현 완료처럼 표현하지 않는다. 포트폴리오 제출 자료는 제품 완료 판정을 대체하지 않는다(DONE-01).

## 5. 우선순위 및 Cut-line

### 출시 차단 (제거 불가)

| 항목 | 요구사항 |
|---|---|
| 서버 측 인가와 비공개 문서 누출 방지 | AUTHZ-01~03, SRCH-01, SRCH-02 |
| File-first 실패 상태 노출과 원본 보존 | STO-01, STO-02 |
| 안전한 Re-index, 백업·복구 검증 | IDX-01~06, OPS-04~06 |
| CSRF, XSS(Next.js 렌더링 포함), 경로 검증, 비밀값 외부화 | SEC-03, SEC-05, SEC-06 |
| 접속 방식·Git 원격·데이터 등급·보관 기간 소유자 확인 | DONE-09 |

### 이미 뺀 것 (TKIK001-D006)

팀 공유·팀 공간, 가입 승인 흐름, Synthesis, Smart Paste, 고급 Full-text 랭킹·하이라이트, 관리자 대시보드 시각화, Archive 복원 UI(CLI Runbook으로 대체), KPI 자동 집계(수동 집계).

### 일정 지연 시 축소 (AI 제안, Sun&Moon 확정 2026-12-01)

1. 편집 중 실시간 미리보기 — 저장 후 보기 렌더링은 유지
2. 공개 문서 목록 페이지와 비로그인 Tag·검색 — 공개 문서 단건 읽기는 유지(OPEN-10)
3. UI 라이브러리를 쓴 화면 꾸미기 — 기본 화면은 유지
4. 성능 측정(T-30) — 완료 기준이 아니다

권한 검사, 비공개 기본값, 명시적 공개, 오류 상태 가시성, 안전한 복구는 축소 대상이 아니다.

## 6. 배포 준비 체크리스트

| 확인 | 항목 | 요구사항 | 테스트 |
|---|---|---|---|
| [ ] | GitHub OAuth callback이 배포 주소와 일치하고, 소유자가 아닌 계정의 로그인이 거부된다. | AUTH-02, AUTH-08 | T-02 |
| [ ] | `BOOTSTRAP_ADMIN_GITHUB_ID`로 소유자를 지정했고 자동 승격이 없다. bootstrap 설정은 기존 행의 상태/역할을 덮어쓰지 않는다. | AUTH-05 | T-06 |
| [ ] | 비로그인 요청은 공개 문서 읽기만 할 수 있고, 비공개 문서 UUID에는 404가 난다. | AUTHZ-01~03 | T-01, T-07, T-09, T-11 |
| [ ] | 로그인 endpoint에 rate limit이 적용되었다(nginx IP별 + 앱 전체 기준, 인코딩 경로 포함). | SEC-02 | T-08 |
| [ ] | OAuth 비밀값, DB 비밀번호, Git 자격 증명이 Git·이미지·로그에 없다. | SEC-06 | 수동 확인 |
| [ ] | Git 원격 저장소가 비공개다. | SEC-06 | OPEN-05(b) |
| [ ] | Docker Compose(Next.js, Spring Boot, MySQL)가 `restart` 정책으로 재부팅 후 자동 기동되고, 컨테이너 안 앱이 root가 아닌 사용자로 실행된다. `docker` 그룹에는 꼭 필요한 계정만 있다. 백업 Timer는 D009 미해결 질문 4에서 정한 방식으로 설치·실행되었다. | OPS-01 | T-31 |
| [ ] | 전용 포트는 nginx만 받고 등록 IP만 허용한다(`PUBLIC_BIND=0.0.0.0`, 허용 파일 `config/nginx/allow.conf`). Next.js·Spring Boot·MySQL은 `127.0.0.1`에만 바인딩된다. nginx 접근 로그의 IP가 실제 접속 IP다. | SEC-01 | T-31 |
| [ ] | nginx가 앱이 쓰는 전달 헤더(`X-Forwarded-For`·`X-Forwarded-Proto`·`X-Real-IP`)를 접속 정보로 다시 쓰고 위험한 전달 헤더 8개를 비우며(TKIK001-D031 정정), Next.js가 `/api/*`를 Spring Boot로 넘기며, Spring Boot는 전달 헤더를 믿지 않는다. | ARC-08, SEC-04 | T-35 |
| [ ] | DB 컨테이너 healthy 상태 전 앱이 무한 재시작하거나 성공으로 가장하지 않는다. | OPS-02 | T-33 |
| [ ] | 파일·DB·Git 실패를 각각 확인하는 테스트를 통과했다. | STO-02 | T-18, T-19 |
| [ ] | 비공개 문서가 비로그인 요청의 목록·검색·Tag·UUID URL에서 보이지 않는다. | AUTHZ-02, SRCH-01, SRCH-02 | T-09, T-10 |
| [ ] | 공개되어도 되는 데이터만 넣었다. 보관 기간을 정했다. | SEC-08 | OPEN-05(c) |
| [ ] | 백업 성공 시각, 마지막 오류, `GIT_DIRTY`/`INDEX_DIRTY`/`RECONCILE_REQUIRED` 상태를 소유자가 확인할 수 있다. | OPS-07 | T-18, T-19, T-34 |

## 7. 백업·복구 Runbook

복구 훈련 범위는 OPS-05를 따른다. 운영자는 소유자 본인이다(SEC-07).

### 정상 백업

요구사항: OPS-03, OPS-04, STO-09 · 테스트: T-34

1. 서비스 계정에서 백업 User Service를 실행한다.
2. (해당 없음, 원격·공용 잠금 없음 — TKIK001-D027) `GET /api/admin/history`로 미커밋 변경 수와 마지막 실패를 확인한다.
3. 앱 관리 경로의 변경만 검증·stage/commit한 뒤 비공개 원격으로 Push한다.
4. 종료 코드, Push 시각, 원격 상태를 확인한다. Push만 성공하고 미커밋 파일이 남은 상태를 성공으로 처리하지 않는다.

### 문서 검색 인덱스 유실

요구사항: IDX-01~06 · 테스트: T-23, T-24, T-25

1. 앱 쓰기를 중지하거나 유지보수 모드를 설정한다(STO-08).
2. Re-index 사전 검증 결과와 현재 파일 목록을 확인한다(IDX-03).
3. 파일 검증과 DB 대조가 모두 통과할 때만 인덱스를 재구축하고 UUID, `owner_id`, `scope`를 대조한다(IDX-05).
4. DB에만 있는 문서 또는 다른 불일치가 있으면 교체를 중단하고 이전 인덱스를 유지한다. 보고서를 확인하고, 명시적 검토 없이 항목을 삭제하지 않는다(IDX-06).

### 계정 DB 유실

요구사항: AUTH-05, DATA-05 · 테스트: T-06, T-26 · 결정: [TKIK001-D029](../../records/07.decision/TKIK001-D029.md)

계정 DB는 백업하지 않는다(OPS-06 해당 없음). DB를 통째로 잃으면 다음으로 다시 얻는다.

1. 사용자 테이블이 비어 있으면 앱이 시작할 때 `BOOTSTRAP_ADMIN_GITHUB_ID`로 소유자(ADMIN, ACTIVE)를 만든다(AUTH-05).
2. 소유자로 로그인해 관리 화면(`/admin`)에서 Re-index를 실행한다. md 파일로 문서 색인을 다시 만든다.
3. 감사 기록(누가 언제 만들고 공개하고 보관했나)은 서버 Git 이력으로 본다: `git -c safe.directory=/srv/data/aidev-tkik001/contents -C /srv/data/aidev-tkik001/contents log --format='%cI %s'`.
4. 사용자 행은 있지만 `ACTIVE` ADMIN이 없으면 앱은 자동 승격하지 않는다(T-26). 서비스를 멈추고, DB에 직접 접속해 설정된 소유자 행만 확인한 뒤 고친다: `UPDATE users SET status='ACTIVE' WHERE github_id=<BOOTSTRAP_ADMIN_GITHUB_ID> AND role='ADMIN';` 다른 행은 건드리지 않는다.
5. 비밀 설정(`.env`의 OAuth Secret, DB 비밀번호)은 저장소에 없다. 잃으면 GitHub OAuth App에서 Secret을 다시 만들고 DB 비밀번호를 새로 정한다.

### 보관 문서 복원

요구사항: STO-05, STO-06 · 화면 없음(TKIK001-D006)

1. 서비스를 유지보수 모드로 두고 공용 락을 얻는다.
2. `.archive/`에서 대상 UUID 파일을 확인하고 원래 경로(`private/` 또는 `public/`)로 옮긴다.
3. Re-index를 실행해 인덱스에 다시 넣고, 소유자·범위·검색 결과를 확인한다.
4. Git commit 후 복원 작업자와 결과를 운영 기록에 남긴다.

### 파일 손상

요구사항: OPS-05, STO-05, STO-06 · 테스트: T-21, T-28

1. 대상 UUID와 권한, Git 상태를 확인한다.
2. Git 이력에서 복구할 버전을 선택하고 검토 후 복원한다. 복구 명령은 무검토로 전체 파일에 적용하지 않는다.
3. Re-index 후 소유자·범위·검색 결과를 확인한다.
4. 복구 작업자와 결과를 운영 기록에 남긴다.

### 서버 전체 복원

요구사항: OPS-01, OPS-02, OPS-05, OPS-06, SEC-06 · 테스트: T-32, T-33

1. 서버에 비밀 설정을 안전한 배포 절차로 복원한다. Git 저장소에서 비밀값을 가져오지 않는다.
2. 원격에서 `contents`를 clone하고 Docker Compose 서비스(Next.js, Spring Boot, MySQL)를 구성한다.
3. DB를 시작하고 readiness(`healthcheck`)를 확인한 후 Spring Boot, Next.js 순서로 시작한다. `depends_on: condition: service_healthy`가 이 순서를 지킨다.
4. 보호된 DB 백업을 복원해 소유자 계정을 먼저 확인한다. 백업이 없으면 bootstrap 절차로 소유자만 만든다.
5. Re-index 전체 검증을 수행한 뒤 권한 경계, 로그인, 공개 문서 읽기를 확인한다.
6. 백업 Push 재개 전 저장소 원격·브랜치·계정 권한을 재검증한다. IP 허용 목록을 다시 적용한다.

### IP 허용 목록 갱신·nginx 다시 읽기

요구사항: SEC-01 · 결정: [TKIK001-D031](../../records/07.decision/TKIK001-D031.md) · 테스트: T-31

사용자의 IP가 바뀌었을 때. 서버에 접속할 수 있어야 한다.

1. `sudo editor /srv/data/aidev-tkik001/config/nginx/allow.conf` — `allow <IP>;` 줄을 고친다(예시: `docker/nginx/allow.conf.example`). 실제 IP는 저장소에 적지 않는다.
2. `docker compose exec nginx nginx -t` — 설정 검사. 실패하면 3을 하지 말고 파일을 고친다(지금 설정은 그대로 동작 중).
3. `docker compose exec nginx nginx -s reload` — 접속을 끊지 않고 새 목록을 읽는다.
4. 새 IP에서 화면이 열리는지, `docker compose logs --since 5m nginx`에 그 IP가 200으로 남는지 본다. 등록하지 않은 IP는 403이다.

nginx 설정(`docker/nginx/nginx.conf`)을 바꾼 뒤에도 2·3을 한다. nginx 컨테이너 자체를 다시 만들 때는 `docker compose up -d nginx`.

## 8. 테스트 증거 및 릴리스 판정

`docs/evidence/`에 환경, 실행 명령, 결과, 실패 및 조치, 검토자를 기록한다. 이 표가 증거 목록의 원본이다.

| ID | 증거 | 담는 테스트·기록 | 받치는 완료 기준 |
|---|---|---|---|
| EV-01 | 로그인·인가, 비공개 문서 누출 방지, `/api` 전달 테스트 결과 | T-01~T-03, T-05, T-07~T-12, T-35 | DONE-02, DONE-04 |
| EV-02 | 소유자 외 로그인 거부, bootstrap 복구, 권한 DB 백업 복원 결과 | T-02, T-03, T-06, T-26, T-27 | DONE-04, DONE-06, DONE-07 |
| EV-03 | File-first의 DB 실패/Git 실패, 범위 변경·보관 보상, 동시 수정 결과 | T-18~T-22 | DONE-04 (결함 판단 근거) |
| EV-04 | Re-index 성공·실패, DB 단독 항목 발견 시 기존 인덱스 보존, 데이터 일치, 보관 제외 결과 | T-23~T-25, T-28 | DONE-06, DONE-07 |
| EV-05 | IP 허용 목록·바인딩 점검, 재부팅 후 자동 기동, 앱/DB 재기동, 백업 실패 재시도 결과 | T-31, T-33, T-34 | DONE-08 |
| EV-06 | 원격 Git clone 복원 결과 | T-32 | DONE-08 |
| EV-07 | 고정 검색 데이터셋 결과와 알려진 제한 | T-29 | DONE-05 |
| EV-08 | 입력 방어 테스트 결과 | T-13~T-17 | DONE-04 |
| EV-09 | 성능 측정 결과와 측정 환경 | T-30 | 측정 기록 (완료 기준 아님) |
| EV-10 | 사용 기록: 사용일, 문서 수, 공개 문서와 비로그인 읽기 확인 | K-03, K-04 | DONE-03 |
| EV-11 | 결함 목록과 조치, Critical/High 건수 | K-09 | DONE-04 |
| EV-12 | 최종 판정 기록: 완료 기준별 충족 여부, 릴리스 상태, 차단 항목 | DONE-01~09 | DONE-01, DONE-10 |
| EV-13 | 소유자 확인 기록: 접속 방식(D003·D004), Git 원격, 데이터 등급, 보관 기간 | 수동 기록 | DONE-09 |

미완료 기준은 완료처럼 표시하지 않는다. 미달하면 릴리스 상태를 `Alpha`로 유지하고 차단 항목을 기록한다(DONE-10).

## 9. 관련 문서

- [v0.9.1 Master](./ai-thinking-archive-v0.9.1-master.md)
- [v0.9.1 Product & Architecture](./ai-thinking-archive-v0.9.1-spec.md)
- [v0.9.1 Technical Specification & KPI](./ai-thinking-archive-v0.9.1-metrics-tech.md)
- [v0.9.1 Executive Summary](./ai-thinking-archive-v0.9.1-summary.md)
