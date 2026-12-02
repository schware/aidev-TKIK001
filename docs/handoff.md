# 세션 인계 문서 (다음 Claude Code 세션이 먼저 읽을 것)

- 작성: 2026-12-02, AI Agent (claude_code), drafted_by: ai_agent
- 기준 커밋: `main` `73fe9c3` (PR #20 merge 직후)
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
| 지금 위치 | **구현 D1~D10 완료(2026-12-02, 계획보다 약 8일 빠름).** 다음은 독립 AI 검토(#21), 브라우저 확인, D11 배포 |
| 테스트 | Spring Boot 206개, 보안 모음(`securityTest`) 116개, Next.js 21개 — 모두 통과(2026-12-02) |

## 2. 반드시 지킬 작업 방식 (Sun&Moon과 합의된 것)

`CLAUDE.md`와 `~/.claude/CLAUDE.md`의 규칙에 더해, 이 프로젝트를 진행하며 굳어진 방식이다.

### 대화
- 모든 응답은 한국어, 사용자 호칭은 "Sun&Moon". 코드·명령·기술 용어는 원어 그대로.
- **질문은 한 번에 하나.** 고를 것이 있으면 후보 표(기술적으로 맞는가 / 유지보수가 가능한가 / 10년 뒤에도 괜찮은가) + 추천과 이유.
- Sun&Moon이 설명을 더 요청하면 **비유와 예시로 쉽게** 다시 설명한다("렌더링", "저장소 밖", uid 10001 등을 그렇게 설명했다). 미안해하지 않도록 한다.
- 모르면 추측하지 말고 확인한다. 확인한 사실에는 출처와 날짜, 확인하지 않은 것은 "가정"으로 표시한다.

### 작업 흐름 (issue 하나 = 일정 하루)
1. Sun&Moon이 "Dn issue 제목과 내용 정리해 주세요" → AI가 **issue 초안**(목적 / 이 이슈를 맡는 Claude Code에게 / 먼저 정할 것 / 할 일 / 완료 조건 / 관련 기록)을 쓴다. 초안 끝에 "참고할 점"을 짧게 붙인다.
2. Sun&Moon이 GitHub에 직접 등록하고 번호를 알려 준다.
3. "작업 진행" → `main` 최신화 → 할 일 순서를 보여 주고 → "먼저 정할 것"을 **하나씩** 묻는다.
4. 답을 받으면 **결정 후보**(`records/07.decision/TKIK001-Dnnn.md`, `status: proposed`, `drafted_by: ai_agent`)를 쓴다. **`decided`로 바꾸는 것은 Sun&Moon만 한다.** 결정된 뒤에만 구현한다.
5. 구현 → 테스트(컨테이너) → Docker 실제 확인 → 문서(`docs/design/`, `current-state.md`, 명세, `docs/evidence/`).
6. Sun&Moon이 "branch, commit, PR 부탁해요" → branch `feat/<issue>-<짧은이름>`, commit 하나, 메시지에 `Record-Refs`, PR 본문에 **`Closes #N`** + PR 템플릿 체크리스트 + 위험 등급. **merge는 Sun&Moon이 한다.**
- 결정 후 Sun&Moon의 답(미해결 질문의 답 등)은 결정 본문을 바꾸지 않고 **"답 (Sun&Moon, 날짜)" 또는 "구현 조정" 절**로 덧붙였다(D017, D020, D030).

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
| 운영 서버 | lenovo-debian (D002). 아직 배포 안 함 |
| 데이터 폴더 | `/srv/data/aidev-tkik001/contents/{private,public,.archive}` + `.git`(앱이 만듦), 소유자 uid·gid **10001**(컨테이너 사용자). `run/`은 만들어 두었지만 지금 쓰지 않음 |
| 브라우저 주소 | `http://localhost:3000` (VS Code 포트 전달). Next.js가 `/api/*`를 Spring Boot로 넘김 |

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
- **서버 메모리 부족:** 5.7 GB 중 VS Code Java 확장(redhat.java)이 약 1.4 GB를 쓴다. 이때 테스트가 22분까지 걸렸다(평소 2~5분). Sun&Moon에게 알렸고 아직 결정 없음.

## 4. 구조 요약

- **Spring Boot 4.2 / Java 25** (`src/backend`, 패키지 `io.github.schware.archive`): `auth/`(OAuth·세션·CSRF·rate limit), `document/`(저장·검색·공개·Re-index·관리 API), `document/file/`(파일 저장·Front Matter), `history/`(git commit), `query/`(SQL 테이블 후보). 자세한 것은 `docs/design/backend.md`.
- **Next.js 16.4.6** (`src/frontend`): `/documents`, `/documents/{uuid}`, `/documents/new`, `/documents/{uuid}/edit`, `/p`, `/p/{slug}-{id}`, `/admin`. `src/proxy.ts`(공개 주소 301·404), `src/components/Markdown.tsx`(렌더링·정제 하나). 자세한 것은 `docs/design/frontend.md`.
- **저장 흐름:** md 파일 먼저(원자적 쓰기·재파싱) → DB 색인·감사 이벤트 → git commit. 파일이 원본, DB는 색인(ARC-01).

## 5. 결정 요약 (TKIK001-D001~D030, 모두 `decided`)

| ID | 한 줄 | 위험 |
|---|---|---|
| D001 | 화면 React + TypeScript | medium |
| D002 | 개발 dell-debian, 운영 lenovo-debian | low |
| D003 | 외부 접속 DuckDNS + 전용 포트 + IP 허용 목록 (미해결 3: 리버스 프록시) | high (검토됨 B-1·B-2) |
| D004 | 파일럿 HTTP, HTTPS는 2027 | high (검토됨) |
| D005 | 고른 문서만 로그인 없이 공개 | high (**검토 기록 없음 → #21**) |
| D006 | 개인 아카이브로 범위 축소 | medium |
| D007 | Next.js 화면 서버, 세션 쿠키, 렌더링은 Next.js | medium |
| D008 | Spring Boot 4.2 + Java 25 | low |
| D009~D012 | Docker+Compose, dell은 root 데몬, 개발 MySQL named volume, Gradle Kotlin DSL | low~medium |
| D013 | OAuth 경로 `/api/auth` 아래 | low |
| D014 | 세션은 메모리(단일 인스턴스) | low |
| D015 | DB 테스트는 Testcontainers | medium |
| D016 | 공개 주소 `/p/{ascii-slug}-{uuid앞8}` | medium |
| D017 | `query` 유형, 유형별 폼, Tag `_`·`.`·대소문자 보존, 테이블 이름은 Tag 후보 | medium |
| D018 | 코드 `/srv/projects`, 데이터 `/srv/data`, 소유자 10001 | medium |
| D019 | Front Matter는 SnakeYAML Engine(YAML 1.2) | medium |
| D020 | 테이블 후보는 JSqlParser (Oracle·MS-SQL) | low |
| D021 | Markdown: react-markdown + sanitize + highlight | medium |
| D022 | 스타일: 공통 CSS + CSS Modules | low |
| D023 | 화면 테스트: Vitest + Testing Library + jsdom | low |
| D024 | 비로그인 공개 목록·Tag·검색 | high (**→ #21**) |
| D025 | 검색어는 단어별 `+"단어"`, 2글자 이상 | medium |
| D026 | 저장 실패 상태는 따로 저장 안 함(응답 구분 + log + Re-index) | medium |
| D027 | Git은 서버 안 이력만, 원격·push·백업 없음 | medium |
| D028 | git 명령을 ProcessBuilder로 | medium |
| D029 | Re-index는 버튼으로만, 파일 기준 교체, 계정 DB 백업 없음 | medium |
| D030 | 로그인 rate limit(전체 1분 30번), 실용 CSP, 독립 검토는 새 세션 | high (**→ #21**) |

규칙 형태의 요약은 `current-state.md`에 결정 ID와 함께 있다.

## 6. 남은 일 (우선순위 순)

| # | 할 일 | 누가 | 상태·메모 |
|---|---|---|---|
| 1 | **독립 AI 검토** — issue **#21** | Sun&Moon이 새 세션에서 | 안내서 `docs/reviews/2026-12-02-d10-independent-review-brief.md`. 결과가 오면 Blocking은 D11 전에 고치고 `docs/evidence/`에 남긴다. 정합성 확인 요청: **D004("수정·삭제 위험은 백업 복원으로 대응")와 D027·D029(백업 없음)** |
| 2 | **브라우저 확인** | Sun&Moon(로그인 필요) | `docs/evidence/2026-12-02-d5-publish-screens.md` 4절 체크리스트 + D6 검색·Tag, D7 탭 두 개 409, D9 `/admin`, **D10 CSP로 화면이 깨지지 않는지**. 개발 DB에 실제 문서는 아직 0건 |
| 3 | **D11 배포 issue 정리** | AI가 초안 | Sun&Moon 제안대로 둘로 나눈다: ① 배포 방법 정리(결정·Runbook, AI 주도) ② 실제 배포와 확인(Sun&Moon 실행) |
| 4 | 서버 메모리 | Sun&Moon | VS Code Java 확장을 꺼 둘지 등 |

### D11 전에 정할 것 (결정 필요)
- 브라우저와 Next.js 사이에 **리버스 프록시**를 둘지 (D003 미해결 3). 두면 로그인 rate limit을 IP별로 더한다(D030 구현 조정, `plan.md`).
- lenovo-debian의 **Docker 방식·MySQL 데이터 위치** (D010·D011 미해결 질문).
- 운영용 **GitHub OAuth App**(callback = DuckDNS 도메인 + 전용 포트, HTTP), **DuckDNS·포트·IP 허용 목록** 값(저장소에 넣지 않음).
- **회사 쿼리(Oracle·MS-SQL)를 넣기 전에** 데이터 등급 처리(SEC-08과 충돌 가능, `plan.md`).
- OPEN-05(c) 보관 기간(미결).

### 그 뒤 일정 (impl-ops §2·§3, 사용일은 달력 기준)
D11 배포 → D12~D16 실제 사용 5일(문서 20건 이상, 공개 1건 이상 비로그인 확인) → D13 계정 복구 훈련(지금은 D029 Runbook 기준) → D14 검색 측정(SRCH-04, 20쿼리, `docs/evidence/search-cases-v0.9.csv`) → D15·D17 결함 수정 → D18 정리 → D19(12/29) 최종 판정(MVP/Alpha) → 12/30~31 포트폴리오.

### MVP 이후로 미룬 것
`docs/plan.md` §4. 특히 **"AI Agent에게 시키던 일(생각 정리, 쿼리 수정)을 앱이 점점 대신하게"** 하는 Sun&Moon의 목표(검색 → 규칙 → LLM API → 문서 저장 → 규칙 승격)가 있다.

## 7. 알려진 문제와 함정

| 내용 | 어디 |
|---|---|
| `SecurityTest.anonymousMeSaysNotAuthenticatedAndIssuesCsrfCookie` 간헐 실패 1회, 원인 미확인(이후 6회 연속 통과) | D8·D10 증거 |
| 로그인 rate limit은 IP별이 아니라 전체 기준 | D030 구현 조정 |
| CSP 실제 브라우저 확인 안 함 | D10 증거 |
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
| 독립 검토 | **#21 (열림)** | — | (결과 대기) |

모든 issue #1~#19는 닫혔고 PR은 모두 merge됐다(2026-12-02 `gh` 확인).

## 9. 새 세션이 시작할 때

1. `git checkout main && git pull` (로컬에 `feat/*` branch가 남아 있을 수 있다).
2. `CLAUDE.md`가 말하는 문서(`project.yaml`, `.framework/specification/00.common/README.md`, `07.decision/README.md`, `current-state.md`)와 **이 문서**를 읽는다.
3. Sun&Moon에게 6절 "남은 일" 중 무엇부터 할지 묻는다. 독립 검토 결과(#21)가 와 있으면 그것부터 본다.
4. 이 문서가 낡았으면(새 결정, 새 issue) 같은 PR에서 함께 고친다.
