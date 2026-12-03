# 세션 인계 문서 (다음 Claude Code 세션이 먼저 읽을 것)

- 작성: 2026-12-02, AI Agent (claude_code), drafted_by: ai_agent
- 갱신: 2026-12-03 (#21 검토 반영, nginx, 화면 다듬기, 로그인 화면, md 파일 불러오기, D031·D032, lenovo 배포, #35 문서 유형 공통코드 D033)
- 기준 커밋: `main` `663f71b` (PR #34 merge 직후) + 작업 트리(#35 구현, lenovo Runbook 보탬)
- 목적: 이 문서만 읽어도 지금까지의 맥락, 작업 방식, 남은 일을 알고 이어서 일할 수 있게 한다(00.common §4).
- 이 문서는 **요약**이다. 규칙의 원본은 `CLAUDE.md`, `.framework/`, `current-state.md`, `records/07.decision/`이다. 서로 다르면 원본을 따르고 이 문서를 고친다.

---

## 1. 한눈에 보기

| 항목 | 내용 |
|---|---|
| 프로젝트 | TKIK001 — AI Thinking Archive. 생각이 발전하는 과정을 쓴 Markdown 문서를 모아 Tag와 링크로 연결해 보여 주는 **개인** 아카이브 (TKIK001-D006) |
| 사용자 | 소유자 1명(Sun&Moon). GitHub OAuth로 로그인. 소유자가 고른 문서만 로그인 없이 공개 (D005) |
| 명세 | `docs/reference/ai-thinking-archive-v0.9.1-*.md` (master가 우선). 결정이 바뀌면 명세도 함께 고쳐 왔다(변경 내역 C-xx) |
| 일정 | `docs/reference/ai-thinking-archive-v0.9.1-impl-ops.md` §2·§3. 원래 D1=12/2 ~ D19=12/29 |
| 지금 위치 | **구현 D1~D10 + D11 전 작업 완료(2026-12-03).** #21 독립 검토 반영(nginx D031, #26), 화면 다듬기(#25·#30), md 파일 불러오기(#31). **lenovo-debian 운영 배포 1차 완료(2026-12-03, 컨테이너 4개 healthy, 집 안 접속 됨).** 남은 확인은 `docs/evidence/2026-12-03-d11-lenovo-deploy.md` 4절 |
| 테스트 | Spring Boot 244개, 보안 모음(`securityTest`) 145개, Next.js 58개(2026-12-03, #37 뒤) — 모두 통과 |

## 2. 반드시 지킬 작업 방식 (Sun&Moon과 합의된 것)

`CLAUDE.md`와 `~/.claude/CLAUDE.md`의 규칙에 더해, 이 프로젝트를 진행하며 굳어진 방식이다.

### 대화
- 모든 응답은 한국어, 사용자 호칭은 "Sun&Moon". 코드·명령·기술 용어는 원어 그대로.
- **질문은 한 번에 하나.** 고를 것이 있으면 후보 표(기술적으로 맞는가 / 유지보수가 가능한가 / 10년 뒤에도 괜찮은가) + 추천과 이유.
- Sun&Moon이 설명을 더 요청하면 **비유와 예시로 쉽게** 다시 설명한다("렌더링", "저장소 밖", uid 10001 등을 그렇게 설명했다). 미안해하지 않도록 한다.
- **작은 변경은 짧게 말한다**(Sun&Moon 2026-12-03: 경로 한 줄 바꾸는 데 설명이 너무 길었다). "무엇을, 몇 줄"만 말하고, 규칙이 꼭 요구하는 절차(결정 기록, 독립 검토)만 따로 알린다.
- Sun&Moon이 확신 없이 답해도 괜찮다고 말해 준다. "범위가 커지지 않나요?" 같은 되묻기를 반긴다.
- 모르면 추측하지 말고 확인한다. 확인한 사실에는 출처와 날짜, 확인하지 않은 것은 "가정"으로 표시한다.

### 작업 흐름 (issue 하나 = 일정 하루)
1. Sun&Moon이 "Dn issue 제목과 내용 정리해 주세요" → AI가 **issue 초안**(목적 / 이 이슈를 맡는 Claude Code에게 / 먼저 정할 것 / 할 일 / 완료 조건 / 관련 기록)을 쓴다. 초안 끝에 "참고할 점"을 짧게 붙인다.
2. Sun&Moon이 GitHub에 직접 등록하고 번호를 알려 준다.
3. "작업 진행" → `main` 최신화 → 할 일 순서를 보여 주고 → "먼저 정할 것"을 **하나씩** 묻는다.
4. 답을 받으면 **결정 후보**(`records/07.decision/TKIK001-Dnnn.md`, `status: proposed`, `drafted_by: ai_agent`)를 쓴다. **`decided`로 바꾸는 것은 Sun&Moon만 한다.** 결정된 뒤에만 구현한다.
5. 구현 → 테스트(컨테이너) → Docker 실제 확인 → 문서(`docs/design/`, `current-state.md`, 명세, `docs/evidence/`).
6. Sun&Moon이 "branch, commit, PR 부탁해요" → branch `feat/<issue>-<짧은이름>`, commit 하나, 메시지에 `Record-Refs`, PR 본문에 **`Closes #N`** + PR 템플릿 체크리스트 + 위험 등급. **merge는 Sun&Moon이 한다.**
- 결정 후 Sun&Moon의 답(미해결 질문의 답 등)은 결정 본문을 바꾸지 않고 **"답 (Sun&Moon, 날짜)" 또는 "구현 조정" 절**로 덧붙였다(D017, D020, D030, D003, D009~D011).
- 사실과 다른 표현은 결론 옆에 "정정: 본문 끝 정정 절 참조"만 붙이고 끝에 **정정 절**(07.decision §7.3, D025·D031).
- 확정된 결론을 바꾸면 새 결정으로 쓰고 기존 기록 끝에 조정 절을 덧붙인다. 이것은 **독립 AI 검토 대상**(00.common §12.3, 예: D032가 D018의 운영 경로를 바꿈).
- **log·감사 기록 (TKIK001-D035, Sun&Moon 2026-12-03 "코딩은 규칙을 만들어서"):** 기능마다 설계 문서에 시스템 log와 감사 기록(남기는지·이유)을 정한 뒤 구현한다. issue 초안에 늘 넣는다. 배포 전에 log 보관·감사 범위를 확인하고, 없으면 멈춘다. 운영을 물으면 부족한 점까지 답한다. Sun&Moon은 BO·POS 운영 경험으로 "했다/안 했다" 분쟁을 감사 log로 찾아 왔고 log를 중요하게 여긴다. 시스템 log(짧게, 처리 결과)와 감사 기록(오래, 누가 무엇을)을 구분해 말한다.
- **화면 선택(개수, 문구, 버튼 위치 등)은 결정 기록 없이** 증거 문서의 "정한 것" 표에 남긴다(#25·#30·#31). 기술·구조·규칙이 바뀔 때만 결정 기록.
- issue가 아닌 작은 요청도 Sun&Moon이 "issue로 등록할까요?"를 원하면 초안을 쓴다(#30, #31).
- PR이 merge된 뒤 같은 branch에 push하면 `main`에 안 들어간다(#24 → #27로 다시 올림). push 전에 PR 상태를 본다.

### 판단 기준 (매우 중요)
- **개인 규모 기준(D026·D027·D029):** "일어날 가능성 × 피해 × 복구 쉬움"으로 판단한다. 명세(v0.9.1)는 원래 여러 사용자의 사내 서비스를 전제로 써서 방어·백업 요구가 크다. **원본(md 파일)과 Git 이력은 지키고, 다시 만들 수 있는 것(DB 색인, 계정, 감사 기록)은 백업하지 않는다.**
- **단, 로그인 없이 닿는 경로(공개 문서·로그인)의 방어는 줄이지 않는다**(이슈 #19 지시, D030).
- Sun&Moon은 **과한 방어 코드·과한 백업·외부 서비스 의존(GitHub·클라우드 업로드)을 싫어한다.** 명세를 그대로 옮기기 전에 과한지 먼저 묻는다.
- 나중 아이디어는 결정이 아니라 **`docs/plan.md` "4. 나중에, 필요할 때 정할 것"**에 적는다(Sun&Moon 요청).
- 경로·주소는 ASCII만(Linux 한글 문제, D016·D018).

### 코드
- `.framework/docs/code-standards.md`: log(제목·본문·비밀값 금지), 단위별 설계 문서(`docs/design/backend.md`, `frontend.md`, `dev-environment.md`), 공개 함수 주석.
- 서버에 Java·Node를 직접 쓰지 않는다. 빌드·테스트는 컨테이너 안에서(3절).
- `.framework/`는 고치지 않는다. 키·비밀번호·실제 환경 설정은 저장소에 넣지 않는다.
- `docs/reference/`의 버전별 자료 38개(untracked)는 Sun&Moon 자료다. commit에 넣지 않는다(v0.9.1 명세 파일은 추적 중이며 고쳐 왔다).

## 3. 환경과 명령

| 항목 | 값 |
|---|---|
| 개발 서버 | dell-debian. 코드 `/srv/projects/aidev-tkik001`, 데이터 `/srv/data/aidev-tkik001` (D018) |
| 운영 서버 | lenovo-debian (D002, D032). 코드 `/srv/projects/tkik001`, 데이터 `/srv/data/tkik001`. root Docker, MySQL named volume, GitHub `main`을 읽기 전용 deploy key로 받아 서버에서 빌드. 절차 `docs/deploy/lenovo-debian.md`. **1차 배포 완료(2026-12-03)**, 결과 `docs/evidence/2026-12-03-d11-lenovo-deploy.md` |
| 데이터 폴더 | `/srv/data/aidev-tkik001/contents/{private,public,.archive}` + `.git`(앱이 만듦), 소유자 uid·gid **10001**(컨테이너 사용자). `run/`은 만들어 두었지만 지금 쓰지 않음 |
| 브라우저 주소 | `http://localhost:3000` (VS Code 포트 전달) = **nginx**(D031). nginx → Next.js(`127.0.0.1:3001`) → `/api/*`는 Spring Boot |
| IP 허용 목록 | `${ARCHIVE_DATA_DIR}/config/nginx/allow.conf` (저장소 밖). dell은 Docker gateway `172.21.0.1`을 허용 |

```bash
docker compose build backend frontend && docker compose up -d --wait   # 개발 실행
docker compose logs -f backend

src/backend/scripts/gradle.sh --with-docker test           # Spring Boot 전체 (Testcontainers MySQL)
src/backend/scripts/gradle.sh --with-docker securityTest   # 보안 회귀 모음 (@Tag("security"))
# 처음 한 번 tkik001/gradle-jdk:25-git 이미지(JDK+git)를 자동으로 만든다

docker run --rm -u "$(id -u):$(id -g)" -e HOME=/tmp -v "$PWD/src/frontend:/work" -w /work node:24-slim \
  sh -c 'npx tsc --noEmit && npx eslint . && npm test'      # Next.js 검사·테스트

git -c safe.directory=/srv/data/aidev-tkik001/contents -C /srv/data/aidev-tkik001/contents log --oneline   # 문서 변경 이력
```

- 개발 DB에 합성 데이터를 넣을 때 `mysql` 명령에 `--default-character-set=utf8mb4`를 꼭 붙인다(안 붙이면 한글이 깨져 검색 확인이 틀린다, D6 증거).
- **서버 메모리 부족(dell):** 5.7 GB 중 VS Code Java 확장(redhat.java)이 약 1.4 GB를 쓴다. 이때 테스트가 22분까지 걸렸다(평소 2~5분). Sun&Moon에게 알렸고 아직 결정 없음. lenovo는 15Gi라 여유가 있다.
- frontend만 바꿨으면 `docker compose build frontend && docker compose up -d --wait frontend nginx`.

## 4. 구조 요약

- **Spring Boot 4.2 / Java 25** (`src/backend`, 패키지 `io.github.schware.archive`): `auth/`(OAuth·세션·CSRF·rate limit), `document/`(저장·검색·공개·Re-index·관리 API), `document/file/`(파일 저장·Front Matter), `history/`(git commit), `query/`(SQL 테이블 후보). 자세한 것은 `docs/design/backend.md`.
- **Next.js 16.4.6** (`src/frontend`): `/`(로그인 여부로 두 갈래), `/login`, `/documents`(세 칸 작업 화면), `/documents/{uuid}`, `/documents/new`, `/documents/{uuid}/edit`(md 파일 불러오기), `/p`, `/p/{slug}-{id}`, `/admin`. 모양은 Cobalt Archive 시안(`docs/design/stitch_tkik001/`), 공통 부품 `src/components/ui/`, 로그인 상태 `src/lib/session.ts`. `src/proxy.ts`(공개 주소 301·404), `src/components/Markdown.tsx`(렌더링·정제 하나). 자세한 것은 `docs/design/frontend.md`.
- **nginx** (`docker/nginx/nginx.conf`, D031): 외부 포트는 nginx 하나, IP 허용, 로그인 경로 IP별 limit, 위험한 전달 헤더 비우기.
- **저장 흐름:** md 파일 먼저(원자적 쓰기·재파싱) → DB 색인·감사 이벤트 → git commit. 파일이 원본, DB는 색인(ARC-01).

## 5. 결정 요약 (TKIK001-D001~D035, 모두 `decided`)

| ID | 한 줄 | 위험 |
|---|---|---|
| D001 | 화면 React + TypeScript | medium |
| D002 | 개발 dell-debian, 운영 lenovo-debian | low |
| D003 | 외부 접속 DuckDNS + 전용 포트 + IP 허용 목록 (미해결 1~3은 D031이 답) | high (검토됨 B-1·B-2) |
| D004 | 파일럿 HTTP, HTTPS는 2027 | high (검토됨) |
| D005 | 고른 문서만 로그인 없이 공개 | high (#21 검토: No Issue) |
| D006 | 개인 아카이브로 범위 축소 | medium |
| D007 | Next.js 화면 서버, 세션 쿠키, 렌더링은 Next.js | medium |
| D008 | Spring Boot 4.2 + Java 25 | low |
| D009~D012 | Docker+Compose, dell은 root 데몬, 개발 MySQL named volume, Gradle Kotlin DSL (lenovo 쪽 미해결은 D032가 답) | low~medium |
| D013 | OAuth 경로 `/api/auth` 아래 | low |
| D014 | 세션은 메모리(단일 인스턴스) | low |
| D015 | DB 테스트는 Testcontainers | medium |
| D016 | 공개 주소 `/p/{ascii-slug}-{uuid앞8}` | medium |
| D017 | `query` 유형, 유형별 폼, Tag `_`·`.`·대소문자 보존, 테이블 이름은 Tag 후보 | medium |
| D018 | 코드 `/srv/projects`, 데이터 `/srv/data`, 소유자 10001 (운영 경로는 D032가 조정) | medium |
| D019 | Front Matter는 SnakeYAML Engine(YAML 1.2) | medium |
| D020 | 테이블 후보는 JSqlParser (Oracle·MS-SQL) | low |
| D021 | Markdown: react-markdown + sanitize + highlight | medium |
| D022 | 스타일: 공통 CSS + CSS Modules | low |
| D023 | 화면 테스트: Vitest + Testing Library + jsdom | low |
| D024 | 비로그인 공개 목록·Tag·검색 | high (#21 검토: No Issue) |
| D025 | 검색어는 단어별 `+"단어"`, 2글자 이상 (정정: nginx 오류 로그에는 검색어가 남음, 수용) | medium |
| D026 | 저장 실패 상태는 따로 저장 안 함(응답 구분 + log + Re-index) | medium |
| D027 | Git은 서버 안 이력만, 원격·push·백업 없음 | medium |
| D028 | git 명령을 ProcessBuilder로 | medium |
| D029 | Re-index는 버튼으로만, 파일 기준 교체, 계정 DB 백업 없음 | medium |
| D030 | 로그인 rate limit(전체 1분 30번), 실용 CSP, 독립 검토는 새 세션 | high (#21 검토: W-1 → #23에서 수정) |
| D031 | Next.js 앞 nginx: IP 허용(nginx만), IP별 로그인 limit + 앱 전체 limit, 앱은 전달 헤더를 믿지 않음, 보안 헤더는 Next.js (정정 절 있음) | high (PR #24 검토: W-1·S-2 → #26) |
| D032 | lenovo 운영: root Docker, MySQL named volume, GitHub에서 받아 서버에서 빌드, 운영 경로 `/srv/projects/tkik001`·`/srv/data/tkik001` | medium (**D018을 바꿔 독립 검토 대상 → 대기**) |
| D033 | 문서 유형은 DB 공통코드(`document_types`), 관리 화면에서 추가·수정, 지우지 않고 `use_yn`, 파일·DB 같은 소문자 코드 + FK, Re-index가 모르는 유형 자동 등록, DB 유실은 받아들임 | medium (**D017을 바꿔 독립 검토 대상 → 대기**) |
| D034 | log 4개 서비스를 `${ARCHIVE_DATA_DIR}/logs/<서비스>/` 날짜 파일로(10일, 서비스마다 1 GB), 표준 출력도, logrotate 컨테이너, 요청 번호, 백업 없음 | low |
| D035 | 기능마다 시스템 log·감사 기록을 정한 뒤 구현, 배포 전 log 보관 확인 (작업 규칙) | low |

규칙 형태의 요약은 `current-state.md`에 결정 ID와 함께 있다.

## 6. 남은 일 (우선순위 순)

| # | 할 일 | 누가 | 상태·메모 |
|---|---|---|---|
| 1 | **lenovo-debian 남은 확인** | Sun&Moon 실행 | 배포·집 안 접속은 됨. 남은 것: **nginx 로그의 IP가 실제 접속 IP인지**(Docker gateway면 허용 목록 무의미), 미등록 IP 403, 소유자 로그인, 공개·비공개, 재부팅 자동 기동, 집 밖 접속, 운영 commit. 표는 `docs/evidence/2026-12-03-d11-lenovo-deploy.md` 4절. 결과를 받으면 그 문서에 더한다 |
| 1-1 | **PR #34 merge** | Sun&Moon | D032·Runbook·이 문서·배포 증거 |
| 1-2 | **localhost 문제** | Sun&Moon 실행 | 원인 확인(2026-12-03): lenovo `.env`의 `APP_BASE_URL`이 예시 값 `http://localhost:3000`. 도메인 주소로 고치고 backend 재생성 → 로그인 결과 확인 대기. Runbook 4.2, 증거 5절. 근본 개선(운영용 예시 파일, 미결정)은 남음 |
| 2 | **D032 독립 AI 검토** | Sun&Moon이 새 세션에서 | 안내서 `docs/reviews/2026-12-03-d032-lenovo-deploy-review-brief.md`. 범위가 작다 |
| 2-1 | **#35 문서 유형 (D033)** | 구현·테스트·dell migration 완료(2026-12-03) | 남은 것: Sun&Moon 브라우저 확인(관리 화면 유형 추가 → 새 문서에서 고르기, 사용 중지·다시 사용), branch·commit·PR, **D033 독립 AI 검토**(안내서 아직 없음), lenovo 반영 때 V3 migration. 증거 `docs/evidence/2026-12-03-d033-document-types.md` |
| 2-2 | **#37 log 파일 (D034·D035)** | 구현·dell 확인 완료(2026-12-03) | 남은 것: branch·commit·PR, lenovo 반영 때 `up` 전에 `sudo docker/logs/prepare.sh /srv/data/tkik001 "$(id -g)"`, 다음 날 backend 날짜 파일 확인. 공통 규칙 제안(code-standards §1에 "기능마다 감사 기록 여부", "운영 반영 전 log 보관 확인")은 Sun&Moon이 Rules 저장소에 요청. 증거 `docs/evidence/2026-12-03-d034-file-logs.md` |
| 2-3 | **#38 로그인이 끝난 뒤 화면 처리** | 구현·테스트 완료(2026-12-03, branch `feat/38-session-expiry`, PR #39 위) | 남은 것: Sun&Moon 브라우저 확인(`docs/evidence/2026-12-03-d38-session-expiry.md` 5절), PR merge(#39 다음). `SESSION_TIMEOUT`이 compose에서 backend로 넘어가지 않던 문제도 고침 |
| 3 | **#21 남은 Suggestion** | AI가 issue 초안 | S-1(git 실행 설정 `core.hooksPath` 등 고정, index.lock Runbook), S-3(짧은 공개 id 선점, D016 알려진 제한으로 적어도 됨), S-4(`safeUrl`이 `/\host` 통과), S-5(D018 파일 권한 설명이 실제와 다름). Sun&Moon이 배포 뒤 하자고 함 |
| 4 | 브라우저 확인 | Sun&Moon | 새 화면(#25·#30·#31)은 Sun&Moon이 보고 "생각보다 괜찮다"고 함(2026-12-03). 공개 301의 CSP(S-6 일부)는 공개 문서가 생기면 확인 |
| 5 | #21 검토 결과를 `docs/evidence/`로 | Sun&Moon | #21 issue 댓글에만 있음 |
| 6 | 서버 메모리(dell) | Sun&Moon | VS Code Java 확장을 꺼 둘지 등 |

### 아직 정하지 않은 것
- **회사 쿼리(Oracle·MS-SQL)를 넣기 전에** 데이터 등급 처리(SEC-08과 충돌 가능, `plan.md`).
- OPEN-05(c) 보관 기간(미결).
- AI 결과를 더 쉽게 가져오기(여러 파일, AI가 직접 저장): `plan.md`. 직접 저장은 새 인증 방식이라 high 결정 필요.

### 그 뒤 일정 (impl-ops §2·§3, 사용일은 달력 기준)
D11 배포 → D12~D16 실제 사용 5일(문서 20건 이상, 공개 1건 이상 비로그인 확인) → D13 계정 복구 훈련(지금은 D029 Runbook 기준) → D14 검색 측정(SRCH-04, 20쿼리, `docs/evidence/search-cases-v0.9.csv`) → D15·D17 결함 수정 → D18 정리 → D19(12/29) 최종 판정(MVP/Alpha) → 12/30~31 포트폴리오.

### MVP 이후로 미룬 것
`docs/plan.md` §4. 특히 **"AI Agent에게 시키던 일(생각 정리, 쿼리 수정)을 앱이 점점 대신하게"** 하는 Sun&Moon의 목표(검색 → 규칙 → LLM API → 문서 저장 → 규칙 승격)가 있다.

## 7. 알려진 문제와 함정

| 내용 | 어디 |
|---|---|
| `SecurityTest.anonymousMeSaysNotAuthenticatedAndIssuesCsrfCookie` 간헐 실패 1회, 원인 미확인(이후 6회 연속 통과) | D8·D10 증거 |
| 로그인 rate limit: 앱은 전체 기준, IP별은 nginx | D031 |
| **Next.js cacheComponents는 최근 화면 3개를 입력값째 보존한다.** 새 폼은 저장 성공 때 `key`를 바꿔 비우고, 편집 폼은 `key=uuid:version` (#30에서 고침). 새 입력 화면도 같은 점을 본다 | `frontend.md` |
| `usePathname`·`useSearchParams`를 쓰는 client component는 `<Suspense>` 안 (머리글, 로그인 화면, 홈의 거부 넘김) | `frontend.md` |
| 개발 서버에서 nginx에는 Docker gateway(`172.21.0.1`)로 보인다. 운영은 실제 IP가 보여야 한다(배포 때 확인) | D031, Runbook |
| Docker가 연 포트는 ufw 규칙을 거치지 않는 것으로 알려져 있다(가정). IP 차단은 nginx가 한다 | D031, D032 |
| 편집기 공개 주소 미리보기(`src/lib/slug.ts`)는 서버 `PublicDocumentKeys.slugOf`와 같은 규칙. 서버 규칙을 바꾸면 함께 바꾼다 | `frontend.md` |
| Next.js 16: `middleware` → `src/proxy.ts`, `cacheComponents` 때문에 `useParams`·요청 데이터 화면은 `<Suspense>` 안, `NextRequest.ip` 없음, 클라이언트 `X-Forwarded-For`를 그대로 넘김. 코드 쓰기 전에 `node_modules/next/dist/docs/` 확인 (`src/frontend/AGENTS.md`) | `frontend.md` |
| Spring Boot 4: Jackson 3(`tools.jackson.*`), `@MockitoSpyBean`, `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc` | 테스트 코드 |
| 테스트 `ContentsTestSupport.clean()`은 `.git`까지 지운다. 앱은 저장 중 저장소가 없으면 빈 `init`만 다시 만든다 | D8 증거 |
| `docs/reference/sql.md`(Sun&Moon 쿼리 템플릿)는 CP949 + CRLF | D017 배경 |

## 8. issue·PR 지도

| 일정 | issue | PR | 증거 |
|---|---|---|---|
| D1 | #1 | #2 | `2026-12-01-*` |
| D2 | #3 | #4 | `2026-12-02-d2-login-session-csrf.md` |
| D3 | #5 | #6 | `2026-12-02-d3-authz-public-read.md` |
| D4 | #7 | #8 | `2026-12-02-d4-document-storage.md` |
| D5 | #9 | #10 | `2026-12-02-d5-publish-screens.md` |
| D6 | #11 | #12 | `2026-12-02-d6-search-tags.md` |
| D7 | #13 | #14 | `2026-12-02-d7-concurrency-failure.md` |
| D8 | #15 | #16 | `2026-12-02-d8-git-history.md` |
| D9 | #17 | #18 | `2026-12-02-d9-reindex-admin.md` |
| D10 | #19 | #20 | `2026-12-02-d10-security-regression.md` |
| 독립 검토 (D005·D024·D030) | #21 | — | issue 댓글 (evidence로 옮기기 전) |
| 세션 인계 문서 | — | #22 | 이 문서 |
| D11 전: nginx (D031) | #23 | #24 | `2026-12-02-d11-pre-nginx-reverse-proxy.md` |
| D031 검토 안내서 | — | #27 | `docs/reviews/2026-12-02-d031-…` |
| D031 검토 반영 (로그·헤더) | #26 | #28 | `2026-12-03-d26-log-wording-forward-headers.md` |
| 화면 다듬기 | #25 | #29 | `2026-12-03-d25-ui-polish.md` |
| 로그인 화면·새 시안·폼 초기화 | #30 | #32 | `2026-12-03-d30-login-stitch.md` |
| md 파일 불러오기 | #31 | #33 | `2026-12-03-d31-md-file-import.md` |
| 운영 배포 방식 (D032) | — | (이 문서와 함께) | Runbook `docs/deploy/lenovo-debian.md`, 검토 안내서 `docs/reviews/2026-12-03-d032-…` |

issue #1~#31은 모두 닫혔고 PR #2~#33은 모두 merge됐다(2026-12-03 `gh` 확인).

## 9. 새 세션이 시작할 때

1. `git checkout main && git pull` (로컬에 `feat/*` branch가 남아 있을 수 있다).
2. `CLAUDE.md`가 말하는 문서(`project.yaml`, `.framework/specification/00.common/README.md`, `07.decision/README.md`, `current-state.md`)와 **이 문서**를 읽는다.
3. Sun&Moon에게 6절 "남은 일" 중 무엇부터 할지 묻는다. 배포 확인 결과나 D032 독립 검토 결과가 와 있으면 그것부터 본다.
4. 이 문서가 낡았으면(새 결정, 새 issue) 같은 PR에서 함께 고친다.
