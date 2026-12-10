# TKIK001 — AI Thinking Archive

생각이 발전하는 과정을 AI와 함께 정리한 Markdown 문서를 **혼자 보관하고, Tag로 연결하고, 고른 문서만 로그인 없이 읽게 공개하는** 개인 아카이브입니다.
Obsidian 같은 프로그램을 직접 만들어 보는 것이 목적입니다.

## 무엇을 하나

- **소유자 한 명만 로그인합니다.** GitHub OAuth로 로그인하고, session cookie와 CSRF 보호를 씁니다.
- **문서를 쓰고 보관합니다.** 원본은 Markdown 파일이고, 바뀐 이력은 Git에 남깁니다. DB는 검색을 위한 색인이라 원본에서 다시 만들 수 있습니다(Re-index).
- **고른 문서만 공개합니다.** 공개한 문서는 로그인 없이 읽을 수 있고, 비공개 문서가 공개 경로(목록, 검색, Tag, 상세)로 드러나지 않는지 test로 확인합니다.
- **Tag와 검색으로 찾습니다.** MySQL full-text(ngram) 검색과 Tag 모아보기를 씁니다.
- **AI가 정리한 md 파일을 불러옵니다.** 외부 AI는 소유자가 직접 쓰고, 앱이 AI로 내용을 보내지 않습니다.

## 만들지 않은 것

팀 공유, 가입 승인, 다중 사용자, 실시간 공동 편집, 앱 안의 자동 AI·RAG, 첨부 파일, 고가용성(HA). 소유자 한 명의 개인 MVP로 범위를 좁혔습니다(TKIK001-D006).

## 구조

```text
브라우저 ── nginx (IP 허용 목록, 요청 제한) ── Next.js (화면, Markdown 렌더링)
                                              └─ /api/* ── Spring Boot (API, 권한 판단)
                                                            ├─ Markdown 파일 (문서 원본)
                                                            ├─ Git (문서 변경 이력)
                                                            └─ MySQL (검색 색인, 계정)
```

- 밖으로 열리는 것은 nginx 하나이고, 나머지 포트는 서버 안(`127.0.0.1`)에만 엽니다.
- 문서 원본은 코드 저장소 밖의 data 폴더에 둡니다.
- log는 컨테이너를 다시 만들어도 남도록 파일로 남기고, 날짜별로 나누어 보관합니다.

## 기술

`Java 25` `Spring Boot 4.2` `Next.js` `TypeScript` `MySQL 8.4` `Flyway` `nginx` `Docker Compose`

## 어떻게 만들었나

[AI Native Development Rules](https://github.com/schware/AI-Native-Development-Rules)를 적용해 AI Agent(Claude Code)와 함께 만들었습니다.

- **결정은 사람이 합니다.** AI Agent는 결정 후보(`proposed`)를 쓰고, `decided`로 바꾸는 것은 소유자만 합니다. 결정 35개를 [`records/07.decision/`](records/07.decision/)에 남겼습니다.
- **Issue 하나씩 진행했습니다.** Issue마다 할 일, 끝났다는 기준, 하지 말 것을 적고, 끝낸 뒤 다음 Issue를 썼습니다.
- **증거로 끝을 확인했습니다.** 실제로 실행한 test와 확인 결과를 [`docs/evidence/`](docs/evidence/)에 남겼습니다. 보안과 배포처럼 위험이 큰 변경은 작업한 session과 다른 AI session에 독립 검토를 맡겼습니다(검토 안내서: [`docs/reviews/`](docs/reviews/)).
- **개인 규모에 맞게 판단했습니다.** "일어날 가능성 × 피해 × 복구 쉬움"으로 보고, 다시 만들 수 있는 것은 백업하지 않았습니다. 다만 로그인 없이 닿는 경로의 방어는 줄이지 않았습니다.
- test: Spring Boot 244개, 보안 145개, Next.js 58개 (2026-12-03, 모두 통과)

## 저장소 지도

| 경로 | 내용 |
|---|---|
| [`src/backend/`](src/backend/) | Spring Boot API |
| [`src/frontend/`](src/frontend/) | Next.js 화면 |
| [`docker-compose.yml`](docker-compose.yml), [`docker/`](docker/) | 컨테이너 구성 (MySQL, backend, frontend, nginx, log 정리) |
| [`docs/design/`](docs/design/) | 단위별 설계 문서 (backend, frontend, 개발 환경) |
| [`docs/reference/`](docs/reference/) | 제품 명세 (v0.9.1, master가 원본) |
| [`docs/evidence/`](docs/evidence/) | 단계마다 확인한 결과 |
| [`docs/deploy/`](docs/deploy/) | 배포 절차 |
| [`records/07.decision/`](records/07.decision/) | 결정 기록 |
| [`current-state.md`](current-state.md) | 이 프로젝트에 지금 적용하는 규칙 |
| [`docs/plan.md`](docs/plan.md), [`docs/journey.md`](docs/journey.md) | 계획과 과정 기록 |

## 실행 (개발)

빌드와 test는 서버에 Java나 Node를 설치하지 않고 컨테이너 안에서 합니다.

```bash
cp .env.example .env    # 값을 채운다. 비밀값은 저장소에 넣지 않는다
sudo mkdir -p /srv/data/aidev-tkik001/contents/{private,public,.archive}
sudo chown -R 10001:10001 /srv/data/aidev-tkik001/contents
docker compose up -d --wait
```

자세한 설정(GitHub OAuth App, IP 허용 목록, data 폴더)은 [`docs/design/dev-environment.md`](docs/design/dev-environment.md)와 [`docs/deploy/`](docs/deploy/)에 있습니다.

## 상태

MVP 기능 구현과 개인 서버 1차 배포를 마쳤습니다(2026-12-03). 실제로 써 보며 완료 기준(문서 20건 이상, 비공개 노출 0건, 검색 정확도 등)을 확인하는 단계입니다.
