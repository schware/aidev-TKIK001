# TKIK001 — AI Thinking Archive

AI와 이야기하며 정리한 생각을 Markdown으로 모아 두는 개인 아카이브입니다.
생각이 어떻게 바뀌어 왔는지 남겨 두고 싶었고, Obsidian 같은 걸 직접 만들어 보고 싶었습니다.
혼자 쓰지만, 몇 개는 골라서 로그인 없이 읽을 수 있게 열어 둡니다.

## 할 수 있는 것

- GitHub 계정으로 로그인합니다. 로그인할 수 있는 사람은 저 한 명입니다.
- 문서를 쓰고 고칩니다. 원본은 Markdown 파일이고, 바뀐 이력은 Git에 남습니다.
- 공개할 문서를 고릅니다. 공개한 문서는 로그인 없이 읽을 수 있습니다. 비공개 문서가 목록, 검색, Tag, 상세 화면으로 새어 나가지 않는지는 test로 확인합니다.
- Tag로 모아 보고, 검색합니다 (MySQL full-text).
- AI가 정리해 준 md 파일을 불러옵니다. AI는 제가 따로 쓰고, 이 앱이 AI에 내용을 보내지는 않습니다.

## 만들지 않은 것

팀 공유, 회원 가입, 여러 사람이 함께 쓰는 기능, 앱 안의 자동 AI, 첨부 파일, 고가용성.
처음에는 팀이 함께 쓰는 서비스로 생각했지만, 혼자 쓰는 MVP로 범위를 줄였습니다(TKIK001-D006).

## 구조

```text
브라우저 ── nginx (IP 허용 목록, 요청 제한) ── Next.js (화면, Markdown 렌더링)
                                              └─ /api/* ── Spring Boot (API, 권한 판단)
                                                            ├─ Markdown 파일 (문서 원본)
                                                            ├─ Git (문서 변경 이력)
                                                            └─ MySQL (검색 색인, 계정)
```

- 밖에서 들어올 수 있는 곳은 nginx 하나뿐입니다. 나머지는 서버 안에서만 엽니다.
- 문서 원본은 코드 저장소 밖에 둡니다. DB의 색인은 언제든 원본에서 다시 만들 수 있습니다.
- log는 파일로 남겨서, 컨테이너를 다시 만들어도 사라지지 않게 했습니다.

## 기술

`Java 25` `Spring Boot 4.2` `Next.js` `TypeScript` `MySQL 8.4` `Flyway` `nginx` `Docker Compose`

## 어떻게 만들었나

AI Agent(Claude Code)와 함께 만들었고, 제가 정리하고 있는 [AI Native Development Rules](https://github.com/schware/AI-Native-Development-Rules)를 그대로 적용해 봤습니다.

- AI는 결정 후보를 쓰고, 정하는 건 제가 했습니다. 그렇게 남긴 결정이 35개입니다([`records/07.decision/`](records/07.decision/)).
- Issue는 하나씩 진행했습니다. 할 일, 끝났다는 기준, 하지 말 것을 먼저 적고, 끝낸 뒤에 다음 Issue를 썼습니다.
- "다 됐습니다"라는 말 대신 실제로 돌린 test와 확인 결과를 남겼습니다([`docs/evidence/`](docs/evidence/)). 보안과 배포처럼 위험한 변경은 다른 AI session에 따로 검토를 맡겼습니다([`docs/reviews/`](docs/reviews/)).
- 혼자 쓰는 서비스라서 "얼마나 자주 일어나나, 일어나면 얼마나 아픈가, 되살리기 쉬운가"로 판단했습니다. 다시 만들 수 있는 것은 백업하지 않았고, 대신 로그인 없이 들어오는 길의 방어는 줄이지 않았습니다.
- test는 Spring Boot 244개, 보안 145개, Next.js 58개입니다(2026-12-03, 모두 통과).

## 저장소 안내

| 경로 | 내용 |
|---|---|
| [`src/backend/`](src/backend/) | Spring Boot API |
| [`src/frontend/`](src/frontend/) | Next.js 화면 |
| [`docker-compose.yml`](docker-compose.yml), [`docker/`](docker/) | 컨테이너 구성 (MySQL, backend, frontend, nginx, log 정리) |
| [`docs/design/`](docs/design/) | 설계 문서 (backend, frontend, 개발 환경) |
| [`docs/reference/`](docs/reference/) | 제품 명세 (v0.9.1, master가 원본) |
| [`docs/evidence/`](docs/evidence/) | 단계마다 확인한 결과 |
| [`docs/deploy/`](docs/deploy/) | 배포 절차 |
| [`records/07.decision/`](records/07.decision/) | 결정 기록 |
| [`current-state.md`](current-state.md) | 이 프로젝트에 지금 적용하는 규칙 |
| [`docs/plan.md`](docs/plan.md), [`docs/journey.md`](docs/journey.md) | 계획과 지나온 과정 |

## 실행해 보기 (개발)

서버에 Java나 Node를 설치하지 않고, 빌드와 test는 모두 컨테이너 안에서 합니다.

```bash
cp .env.example .env    # 값을 채운다. 비밀값은 저장소에 넣지 않는다
sudo mkdir -p /srv/data/aidev-tkik001/contents/{private,public,.archive}
sudo chown -R 10001:10001 /srv/data/aidev-tkik001/contents
docker compose up -d --wait
```

GitHub OAuth App, IP 허용 목록, data 폴더 설정은 [`docs/design/dev-environment.md`](docs/design/dev-environment.md)와 [`docs/deploy/`](docs/deploy/)에 있습니다.

## 지금 상태

기능을 다 만들고 집 서버에 처음 올렸습니다(2026-12-03). 이제 실제로 써 보면서 처음에 정한 완료 기준(문서 20건 이상, 비공개 노출 0건, 검색이 잘 찾는지)을 확인할 차례입니다.
