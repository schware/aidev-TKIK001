# 운영 배포 Runbook (lenovo-debian)

- 작성: 2026-12-03, AI Agent (claude_code), drafted_by: ai_agent
- 결정: TKIK001-D032(배포 방식·운영 경로), D002(운영 서버), D003(외부 접속), D004(HTTP), D018(데이터 폴더), D027(Git 이력), D029(Re-index·계정 DB), D031(nginx)
- 대상: 처음 설치, 새 버전 반영, 되돌리기, 확인. IP 허용 목록 갱신은 Impl-Ops §7 "IP 허용 목록 갱신·nginx 다시 읽기"
- **실제 도메인·포트·IP·비밀값은 이 문서와 저장소에 적지 않는다(D003).** 아래의 `<도메인>`, `<외부포트>`, `<허용IP>`는 자리표시다.

## 1. 한눈에

```text
dell-debian (개발)          GitHub (비공개 저장소)            lenovo-debian (운영)
  PR → merge ──────────────▶  main  ◀── git pull (읽기 전용 deploy key) ── /srv/projects/tkik001
                                                                            └ docker compose build → up
브라우저 ── <도메인>:<외부포트> ── 공유기 ── lenovo:<PUBLIC_PORT> ── nginx(IP 허용) ── Next.js ── Spring Boot ── MySQL
                                                                                  └ /srv/data/tkik001/contents (md 원본 + Git 이력)
```

| 항목 | dell-debian (개발) | lenovo-debian (운영, D032) |
|---|---|---|
| 코드 | `/srv/projects/aidev-tkik001` | `/srv/projects/tkik001` |
| 데이터 | `/srv/data/aidev-tkik001` | `/srv/data/tkik001` |
| `.env`의 `ARCHIVE_DATA_DIR` | `/srv/data/aidev-tkik001` | `/srv/data/tkik001` |
| nginx 열기 | `PUBLIC_BIND=127.0.0.1`, `PUBLIC_PORT=3000` | `PUBLIC_BIND=0.0.0.0`, `PUBLIC_PORT=<내부포트>` |
| `APP_BASE_URL` | `http://localhost:3000` | `http://<도메인>:<외부포트>` |
| GitHub OAuth App | 개발용 | **운영용을 따로** |
| MySQL 데이터 | Docker named volume | Docker named volume (D032) |
| Docker | root 데몬 | root 데몬 (D032) |

`docker-compose.yml`은 두 서버가 같다. 다른 것은 `.env`와 저장소 밖 파일뿐이다.

## 2. 처음 한 번만: 준비

### 2.1 GitHub deploy key (lenovo가 저장소를 읽는 열쇠)

lenovo-debian에서 (소유자 계정):

```bash
ssh-keygen -t ed25519 -f ~/.ssh/tkik001_deploy -N "" -C "lenovo-debian deploy (read-only)"
cat ~/.ssh/tkik001_deploy.pub
```

1. GitHub `schware/aidev-TKIK001` → Settings → Deploy keys → **Add deploy key**
2. Title: `lenovo-debian (read-only)`, Key: 위 공개 열쇠, **Allow write access는 끈다.**
3. lenovo의 `~/.ssh/config`에 더한다:

   ```text
   Host github-tkik001
     HostName github.com
     User git
     IdentityFile ~/.ssh/tkik001_deploy
     IdentitiesOnly yes
   ```

4. 확인: `ssh -T github-tkik001` → "successfully authenticated … does not provide shell access"면 정상.

비밀 열쇠(`~/.ssh/tkik001_deploy`)는 lenovo 밖으로 옮기지 않는다. 서버를 버리거나 의심되면 GitHub에서 이 deploy key를 지운다.

### 2.2 운영용 GitHub OAuth App

GitHub → Settings → Developer settings → OAuth Apps → **New OAuth App**

| 칸 | 값 |
|---|---|
| Application name | `AI Thinking Archive (운영)` |
| Homepage URL | `http://<도메인>:<외부포트>` |
| Authorization callback URL | `http://<도메인>:<외부포트>/api/auth/login/oauth2/code/github` |

- Client ID와 새로 만든 Client secret은 lenovo의 `.env`에만 적는다(2.5).
- 개발용 App과 나눈다. 운영 비밀값이 개발 서버에 없게 하려는 것이다.
- HTTP로 운영한다(D004). callback도 `http://`다.

### 2.3 공유기와 DuckDNS

- DuckDNS 도메인이 집 공인 IP를 가리키는지 확인한다(이미 쓰고 있는 방식, D003).
- 공유기 포트 포워딩: `<외부포트>` → lenovo-debian의 `<내부포트>`(TCP). 보통 두 값을 같게 한다.
- `<내부포트>`는 lenovo에서 쓰지 않는 포트로 고른다(`sudo ss -ltn`으로 쓰는 포트를 먼저 본다. 2026-12-03 기준 sshd와 cups(로컬)만 있다).
- ufw: Docker가 연 포트는 ufw 규칙을 거치지 않는 것으로 알려져 있다(가정). IP 차단은 nginx가 한다(D031). 4절 T-31로 실제로 막히는지 확인한다.

### 2.4 데이터 폴더 (D018, D032)

```bash
sudo mkdir -p /srv/data/tkik001/contents/{private,public,.archive} /srv/data/tkik001/config/nginx
sudo chown -R 10001:10001 /srv/data/tkik001/contents          # 컨테이너 사용자 (D018 결론 4)
```

허용 IP 파일은 2.5에서 코드를 받은 뒤 만든다.

- `contents/`가 원본(md 파일과 Git 이력)이다. 지우지 않는다.
- 허용 파일이 없으면 nginx가 기동하지 않는다(모두 막힘, D031).

### 2.5 코드 받기와 `.env`

```bash
git clone git@github-tkik001:schware/aidev-TKIK001.git /srv/projects/tkik001
cd /srv/projects/tkik001
cp .env.example .env && chmod 600 .env
editor .env
# 허용 IP 파일 (D031): 예시를 복사해 allow <허용IP>; 줄만 남긴다
sudo cp docker/nginx/allow.conf.example /srv/data/tkik001/config/nginx/allow.conf
sudo editor /srv/data/tkik001/config/nginx/allow.conf
# log 폴더 (TKIK001-D034): 소유자 계정 그룹이 sudo 없이 읽고, 다른 사용자는 못 읽는다
sudo docker/logs/prepare.sh /srv/data/tkik001 "$(id -g)"
```

`.env`에서 바꿀 값:

| 이름 | 운영 값 |
|---|---|
| `MYSQL_ROOT_PASSWORD`, `MYSQL_MIGRATION_PASSWORD`, `MYSQL_APP_PASSWORD` | 새로 만든 임의 값 (`openssl rand -base64 24`). 개발 값을 쓰지 않는다 |
| `APP_BASE_URL` | `http://<도메인>:<외부포트>` (OAuth callback이 이 값으로 만들어진다) |
| `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET` | 2.2의 운영용 App |
| `BOOTSTRAP_ADMIN_GITHUB_ID` | 소유자의 GitHub 숫자 ID |
| `ARCHIVE_DATA_DIR` | `/srv/data/tkik001` |
| `PUBLIC_BIND` | `0.0.0.0` (**꼭 바꾼다.** 예시 값 `127.0.0.1`이면 lenovo 자기 자신에게만 열린다 — 2026-12-03 첫 배포 때 실제로 막힘) |
| `PUBLIC_PORT` | `<내부포트>` (예시 값 `3000`은 개발용) |
| `SESSION_COOKIE_SECURE` | `false` (HTTP 운영, D004) |
| `MYSQL_PORT`, `BACKEND_PORT`, `NEXT_PORT` | 그대로. 모두 `127.0.0.1`에만 열린다 |

`.env`는 Git에 넣지 않는다(`.gitignore`). `.framework`(공통 규칙 submodule)는 실행에 필요 없어 받지 않아도 된다.

## 3. 설치 (처음)

```bash
cd /srv/projects/tkik001
docker compose build                 # 처음은 수 분 (Gradle·npm·이미지 받기)
docker compose up -d --wait          # mysql → backend → frontend → nginx 순서로 healthy
docker compose ps
git log -1 --oneline                 # 운영 중인 commit
```

- 계정: 첫 로그인 때 `BOOTSTRAP_ADMIN_GITHUB_ID` 소유자만 만들어진다(AUTH-05).
- 재부팅 뒤 자동 기동: `systemctl is-enabled docker`가 `enabled`이고 컨테이너는 `restart: unless-stopped`다.

## 4. 확인 (배포 체크리스트, Impl-Ops §6)

| # | 확인 | 방법 | 기대 |
|---|---|---|---|
| 1 | 허용 IP에서 화면 | 허용 IP의 브라우저로 `http://<도메인>:<외부포트>/` | 홈이 열린다 |
| 2 | **nginx가 실제 접속 IP를 보는가 (D031 가정)** | `docker compose logs --since 5m nginx` | 줄 맨 앞 IP가 실제 접속 IP. `172.x.0.1`(Docker gateway)이면 **배포를 멈춘다**(허용 목록이 무의미) |
| 3 | T-31 미등록 IP 차단 | 허용하지 않은 IP(예: 휴대폰 데이터망)로 접속 | 403 |
| 4 | T-31 직접 포트 | lenovo에서 `ss -ltn` | 3001·8080·3306은 `127.0.0.1`만, `<내부포트>`만 `0.0.0.0` |
| 5 | 소유자 로그인 | `/login` → GitHub로 소유자 로그인 | 홈이 소유자 화면 |
| 6 | 소유자가 아닌 계정 | 다른 GitHub 계정으로 로그인 | `/login` 거부 안내, 계정 생성 없음 |
| 7 | 문서 저장·공개 | 문서 하나 쓰고 공개 → 비로그인 창에서 `/p/...` | 공개 문서가 열린다 |
| 8 | 비공개 문서 | 비로그인으로 비공개 문서 UUID 주소 | 404 |
| 9 | 변경 이력 | `sudo git -c safe.directory=/srv/data/tkik001/contents -C /srv/data/tkik001/contents log --oneline` | 저장마다 commit |
| 10 | 재부팅 | `sudo reboot` 뒤 1~3 다시 | 자동으로 다시 뜬다 |

결과는 `docs/evidence/`에 남긴다(실제 IP·도메인은 가리고).

### 4.1 집 안에서 접속하기

- **로그인하려면 도메인 주소**(`http://<도메인>:<외부포트>`)로 들어간다. 내부 IP 주소로 들어가면 공개 문서는 보이지만, GitHub 로그인 뒤 돌아오는 주소(`APP_BASE_URL`)가 달라 세션 쿠키가 맞지 않아 로그인이 실패한다.
- 공유기가 내부에서 공인 주소로 나갔다 들어오기(NAT loopback)를 지원하면 그대로 된다. nginx 로그에 보인 IP를 `allow`에 더한다.
- 지원하지 않으면 PC의 hosts 파일에 `<lenovo 내부 IP>  <도메인>`을 적고, 집 내부 대역(예: `allow 192.168.0.0/24;`)을 허용한다. 노트북은 밖에서 이 줄을 막는다.
- 확인은 **`http://`**로 한다(HTTPS 아님, D004). 8080·3001·3306은 `127.0.0.1`에만 열려 다른 PC에서 닿지 않는 것이 정상이다.

### 4.2 처음 배포 때 막혔던 것 (2026-12-03)

| 증상 | 원인 | 해결 |
|---|---|---|
| 다른 PC에서 접속 안 됨, `docker compose ps`에 `127.0.0.1:3000->8080` | `.env`의 `PUBLIC_BIND`·`PUBLIC_PORT`가 예시 값 그대로 | `.env`를 고치고 `docker compose up -d --wait nginx` → `0.0.0.0:<포트>->8080` |
| `https://`로 연결 안 됨 | HTTP 운영(D004) | `http://` |
| GitHub 로그인 뒤 `localhost`로 감 | `.env`의 `APP_BASE_URL`이 예시 값 `http://localhost:3000` 그대로 (Sun&Moon 확인) | `APP_BASE_URL=http://<도메인>:<외부포트>`로 고치고 `docker compose up -d --wait backend`. GitHub OAuth App callback도 같은 주소인지 본다 |

## 5. 새 버전 반영 (PR merge 뒤)

```bash
cd /srv/projects/tkik001
git pull
docker compose build
docker compose up -d --wait
git log -1 --oneline
```

- 바뀐 이미지의 컨테이너만 다시 뜬다. 다시 뜨는 동안 잠깐 접속이 끊긴다.
- 세션은 서버 메모리라 backend가 다시 뜨면 다시 로그인한다(D014).
- nginx 설정(`docker/nginx/nginx.conf`)이 바뀌었으면: `docker compose up -d --force-recreate nginx` (템플릿으로 읽으므로 reload로는 반영되지 않는다, TKIK001-D034). 허용 IP 파일만 바꿨으면 8절의 reload.
- **#37(log 파일)이 처음 들어가는 버전:** `up` 전에 `sudo docker/logs/prepare.sh /srv/data/tkik001 "$(id -g)"`를 한 번 실행한다. **안 하면 backend·frontend가 기동하지 않는다**(Docker가 root 폴더를 만들어 log 파일을 열 수 없음. log가 조용히 빠지지 않게 일부러 멈춘다). 이미 root로 생겼으면 이 명령을 실행하고 `docker compose up -d --wait`로 다시 띄운다.

## 6. 되돌리기

```bash
cd /srv/projects/tkik001
git log --oneline -10               # 돌아갈 commit 고르기
git checkout <commit>
docker compose build && docker compose up -d --wait
# 원인을 고쳐 main에 merge되면: git checkout main && git pull 뒤 5절
```

- 문서 원본은 `/srv/data/tkik001/contents`에 따로 있어 코드를 되돌려도 그대로다.
- DB 스키마(Flyway)는 앞으로만 간다. 스키마가 바뀐 버전에서 되돌릴 때는 확인 후 한다(가정: 지금까지 스키마는 v2, 되돌림 시험 안 함).

## 7. 하지 말 것

- `docker compose down -v`: MySQL 볼륨이 지워진다. 다시 만들 수는 있지만(색인은 Re-index, 계정은 bootstrap, D029) 필요 없이 하지 않는다. 멈출 때는 `docker compose stop` 또는 `down`(볼륨 유지).
- lenovo에서 코드 수정·commit·push: 고칠 것은 dell에서 PR로.
- `.env`, 허용 IP, 비밀 열쇠를 저장소·채팅·issue에 올리기.
- `/srv/data/tkik001/contents`를 지우거나 손으로 고치기(고칠 일이 있으면 Re-index 절차, backend.md).

## 8. 자주 쓰는 명령

```bash
cd /srv/projects/tkik001
docker compose ps
docker compose logs --since 10m backend      # 제목·본문은 log에 없다
docker compose logs --since 10m nginx        # 접근 로그 (IP, 경로, 상태)
docker compose restart backend
```

- IP 허용 목록 갱신 (Impl-Ops §7). 컨테이너 재시작 없이 다시 읽는다:

```bash
sudo editor /srv/data/tkik001/config/nginx/allow.conf     # allow <IP>; 줄 추가
docker compose exec nginx nginx -t && docker compose exec nginx nginx -s reload
```

- **log 파일 보기 (TKIK001-D034):** `/srv/data/tkik001/logs/<서비스>/`, 날짜(UTC)별, 10일 보관. 소유자 계정은 `sudo` 없이 읽는다.

```bash
cd /srv/data/tkik001/logs
grep ERROR backend/app*.log                     # 오류
grep ' 403 ' nginx/access*.log                  # 막힌 접속
grep <rid> nginx/access*.log backend/app*.log   # 요청 번호로 한 요청 잇기
```

- `.env`를 고쳤으면 `restart`가 아니라 `docker compose up -d --wait <서비스>`로 다시 만든다(`restart`는 새 값을 읽지 않는다). `APP_BASE_URL`은 backend.
- 백업은 없다. Git 이력이 서버 안 변경 이력이고, 디스크 고장 위험은 받아들였다(D027).

## 9. (선택) dell에서 쓴 문서 옮기기

dell에 시험이 아닌 문서를 썼다면:

```bash
# dell
sudo tar -C /srv/data/aidev-tkik001 -czpf /tmp/contents.tgz contents
scp -P <ssh포트> /tmp/contents.tgz <lenovo>:/tmp/
# lenovo (설치 전, contents가 비어 있을 때)
sudo tar -C /srv/data/tkik001 -xzpf /tmp/contents.tgz      # 소유자 10001 유지(-p)
# 설치 뒤 /admin → Re-index 실행 (파일 기준으로 목록을 다시 만든다, D029)
```

- `private/{githubId}/` 폴더 이름은 소유자 GitHub 숫자 ID다. 운영 `BOOTSTRAP_ADMIN_GITHUB_ID`와 같아야 Re-index가 받아들인다.
- 옮긴 뒤 `/tmp/contents.tgz`는 양쪽에서 지운다.
