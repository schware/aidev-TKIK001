# D8 Git 변경 이력 (원격 없음) 확인

- 확인: 2026-12-02, AI Agent (claude_code), drafted_by: ai_agent
- 환경: dell-debian, Spring Boot 4.2.0, git (Ubuntu 26.04 패키지, 실행·테스트 이미지), Testcontainers (MySQL 8.4)
- 관련: STO-01, STO-02, OPS-03, OPS-07, T-16, T-19, TKIK001-D026, D027, D028, 이슈 schware/aidev-TKIK001#15

## 1. 범위

- D027: 원격 저장소·push·백업 Timer·공용 잠금 파일 없음. Git은 서버 안 변경 이력.
- D028: 컨테이너에 설치한 `git` 명령을 `ProcessBuilder`로 실행.
- T-34(백업 Push 재시도)는 해당 없음.

## 2. 자동 테스트

```bash
src/backend/scripts/gradle.sh --with-docker test
```

- 테스트 이미지 `tkik001/gradle-jdk:25-git`을 처음 한 번 만들었다(JDK + git).
- 최종 실행: `BUILD SUCCESSFUL in 1m 24s`, 테스트 189개(기존 174 + 15), 실패 0

| 테스트 ID | 테스트 | 결과 |
|---|---|---|
| T-16 | `GitRunnerTest.t16_argumentsAreNotInterpretedByAShell`: `$(touch ...)`, `; touch ...`, 백틱이 인자 그대로 전달되어 파일이 생기지 않음 | 통과 |
| T-16 | `t16_optionLookingInputAfterDoubleDashIsAPath`: `--` 뒤의 `--exec=...`는 경로로만 취급 | 통과 |
| T-16 | `t16_timeoutKillsTheProcess`: 300ms 제한을 넘으면 강제 종료, 4초 안에 반환 | 통과 |
| OPS-03 | `missingExecutableIsAGitException`, `userAndSystemConfigAreNotRead`: git 없음은 예외, `~/.gitconfig`를 읽지 않음 | 통과 |
| STO-01 | `DocumentHistoryTest.initCreatesRepositoryWithFirstCommit`, `startupInitIncludesExistingDocumentsButLazyInitDoesNot` | 통과 |
| T-16 | `commitUsesFixedMessageAndOnlyManagedPaths`: 메시지 `create <UUID>`, 관리 경로 밖(`notes.txt`)·`.tmp-*`는 commit 안 됨, 메시지에 본문 없음 | 통과 |
| T-16 | `t16_uuidWithNewlineOrOptionIsRejected`: 줄바꿈·`--amend`가 든 UUID 거부 | 통과 |
| T-19 | `t19_commitFailureIsGitDirtyAndRecoveryCommitsLeftovers`: `index.lock`으로 commit 실패 → `false`, 미커밋 1, 마지막 실패 기록, ERROR `GIT_DIRTY ...`(본문 없음). 잠금 제거 후 `pending` commit → 미커밋 0, 실패 기록 지워짐 | 통과 |
| D028 | `missingGitDoesNotThrowFromCommit`, `nothingToCommitIsFine`, `archiveMoveIsRecorded` | 통과 |
| STO-01 | `DocumentGitTest.createPublishArchiveAreCommittedWithoutTitles`: API로 생성·공개·보관 → `archive/publish/create <UUID>`, `init`. 메시지에 제목·본문 없음. `/api/admin/history` 미커밋 0 | 통과 |
| AUTHZ | `historyApiIsOwnerOnly`: 비로그인 401 | 통과 |

### 실패와 조치

- `DocumentGitTest`가 처음 실패했다. 테스트가 매번 `.git`을 지우는데, 저장 중 저장소를 다시 만들면서 그 문서 변경까지 `init` commit에 담겼다. 앱 시작 때만 기존 문서를 `init`에 담고, 저장 중 다시 만들 때는 빈 `init`만 만들도록 고쳤다(`startupInitIncludesExistingDocumentsButLazyInitDoesNot`로 확인).
- 전체 실행 중 한 번 `SecurityTest.anonymousMeSaysNotAuthenticatedAndIssuesCsrfCookie`가 실패했다(`No cookie with name 'XSRF-TOKEN'`). 그 테스트만 2번, 전체 1번 다시 실행해 모두 통과했다. 이번 변경과 관계없는 곳이고 **원인은 확인하지 못했다**(가끔 실패하는 테스트로 기록). 다시 나오면 조사한다.

## 3. Docker 실제 환경 (dell-debian)

- backend 이미지: 596 MB → **716 MB** (git 설치로 120 MB 증가, `docker image inspect`).
- 처음 기동: `git history initialized repository=/data/contents`, `git history ready ...`. 서버 `contents/.git` 생성, 소유자 10001.
- 서버 계정으로 이력 읽기:

  ```text
  $ git -c safe.directory=/srv/data/aidev-tkik001/contents -C /srv/data/aidev-tkik001/contents log --format='%h %s %an %cI'
  819acaa init archive-api 2026-12-02T05:18:33Z
  ```

- 재기동: `git history ready`만 나오고 commit 수 1 그대로(저장소를 다시 만들지 않음).

## 4. 확인하지 못한 것

- 브라우저에서 실제 문서를 저장한 뒤 이력이 쌓이는 것(로그인 필요, D5 증거 4절과 함께).
- 디스크 고장 대비는 D027로 하지 않는다.
