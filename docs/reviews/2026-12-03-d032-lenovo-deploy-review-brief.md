# 독립 AI 검토 안내서 (D032 lenovo-debian 운영 배포)

- 작성: 2026-12-03, AI Agent (claude_code), drafted_by: ai_agent
- 근거: 00.common §12.3 "기존 공식 기록의 효력이나 유효성을 변경하는 작업", TKIK001-D030 결론 3
- 대상: `records/07.decision/TKIK001-D032.md`(decided), 배포 Runbook `docs/deploy/lenovo-debian.md`, 그리고 함께 고친 D009·D010·D011·D018의 "답"·"운영 경로 조정" 절, `current-state.md`, Master OPS-01·C-39, Impl-Ops §1·D11, `.env.example`, `application.yml` 주석
- 기준: 이 안내서가 들어간 commit (PR 본문에 적음)

## 이 문서를 받은 검토자(새 AI 세션)에게

- 이 변경을 만든 세션과 **다른 세션**이어야 한다(§12.3). 이 문서는 볼 곳을 줄이려는 안내일 뿐 결론을 정해 주지 않는다. 적힌 설명이 틀렸을 수 있다고 보고 직접 확인한다.
- 먼저 읽는다: `CLAUDE.md`, `current-state.md`, `records/07.decision/TKIK001-D032.md`, `TKIK001-D018.md`, `docs/deploy/lenovo-debian.md`.
- 코드·결정·`status`는 고치지 않는다. 찾은 것만 보고한다.
- 결과는 항목마다 **Blocking / Warning / Suggestion / No Issue**, 근거(파일:줄)와 재현 방법. 결과는 PR이나 issue에 올리고, 사람이 `docs/evidence/YYYY-MM-DD-d032-independent-review.md`로 옮긴다.
- lenovo-debian에 접속할 수 없다. 서버에서 해야 할 확인은 "lenovo-debian에서" 실행할 명령으로 적는다.

## 무엇을 정했나 (요약)

1. lenovo-debian은 이미 설치된 root Docker 데몬을 쓴다(dell과 같음).
2. MySQL 데이터는 Docker named volume(`/srv/docker` 아래).
3. 서버가 GitHub 비공개 저장소 `main`을 **읽기 전용 deploy key**로 받아 서버에서 `docker compose build`.
4. **운영 경로를 `/srv/projects/tkik001`, `/srv/data/tkik001`로 바꿨다.** 이것이 TKIK001-D018 결론 1("개발·운영 경로가 같다")·3(`ARCHIVE_DATA_DIR` 값)을 운영에 한해 바꾼다. 이 때문에 독립 검토 대상이다.

## 반드시 볼 것 (우선순위 순)

### 1. D018을 바꾼 방식이 규칙에 맞는가

- 07.decision §7.3: "기존 결론과 다른 판단은 새로운 결정 파일로 기록". D032를 새 파일로 쓰고, D018에는 결론을 고치지 않고 끝에 "운영 경로 조정" 절만 덧붙였다. 이것으로 충분한가? `replaces`를 쓰지 않고 D018을 `decided`로 둔 것이 맞는가(일부만 바뀜)?
- `current-state.md`의 D018 줄과 새 D032 줄이 서로·결정과 어긋나지 않는가?

### 2. 경로를 바꿔도 동작이 같은가

- `docker-compose.yml`의 `${ARCHIVE_DATA_DIR:-/srv/data/aidev-tkik001}` 두 곳(backend `contents`, nginx `config/nginx`)이 `.env`의 `ARCHIVE_DATA_DIR=/srv/data/tkik001`로 모두 바뀌는가? 경로가 박힌 다른 곳(코드, Dockerfile, 스크립트, 테스트)은 없는가?
- Runbook 2.4의 폴더 만들기·소유자(uid 10001)·허용 파일 순서가 맞는가(clone 전에 `allow.conf.example`을 복사하라고 하지 않는가)?

### 3. Runbook이 안전한가

- deploy key: 쓰기 권한 없음, 이 저장소만, `IdentitiesOnly`. 서버에 소유자 토큰·비밀번호를 두지 않는가?
- `.env`: 운영 비밀값을 새로 만들고, 개발 값·운영 OAuth App을 나누라고 하는가? 저장소·채팅에 올리지 말라고 하는가?
- 노출: `PUBLIC_BIND=0.0.0.0`은 nginx 하나뿐이고 3001·8080·3306은 `127.0.0.1`인가(compose 확인)? 4절 확인 2번(nginx가 실제 접속 IP를 보는가, D031 가정)과 3번(T-31)이 배포를 멈출 기준으로 충분한가?
- ufw와 Docker 포트: Runbook은 "Docker가 연 포트는 ufw를 거치지 않는다(가정)"라고 적었다. 이 가정이 틀리면(ufw가 막으면) 무엇이 달라지는가? 반대로 이 사실 때문에 생기는 위험은 없는가?
- 7절 "하지 말 것": `down -v`, lenovo에서 commit 등. 빠진 것은?
- 6절 되돌리기: Flyway 스키마가 앞으로만 가는 점을 충분히 경고하는가?

### 4. 실제 값이 저장소에 없는가 (D003)

- D032, Runbook, 이 안내서에 실제 도메인·포트·IP·계정 ID·비밀값이 없는가? (작성 세션은 lenovo의 SSH 포트 번호를 D032 표에서 지웠다.)

## 알려진 사항 (새로 보고하지 않아도 됨)

- 실제 배포와 4절 확인은 아직 하지 않았다(Sun&Moon이 lenovo에서 한다).
- 백업 없음, 디스크 고장 위험 수용은 TKIK001-D027에서 정했다.
- MySQL을 named volume에 두는 것은 TKIK001-D029(계정 DB 백업 없음, 다시 만듦) 위에서 고른 것이다.
- D032의 `decided_at`은 Sun&Moon이 적은 값이다.

## 확인에 쓸 명령 (dell-debian)

```bash
grep -rn 'aidev-tkik001' --include=*.yml --include=*.conf --include=*.java --include=*.ts --include=*.tsx --include=*.sh --include=Dockerfile . | grep -v node_modules
docker compose config | grep -n -A2 'published\|source:'
ARCHIVE_DATA_DIR=/srv/data/tkik001 PUBLIC_BIND=0.0.0.0 docker compose config | grep -n 'tkik001\|host_ip'
```
