# Current State

이 파일에는 이 프로젝트에만 적용하는, 지금 유효한 규칙을 적는다. 공통 규칙은 `.framework/specification/`에 있으므로 여기에 반복하지 않는다.

- 규칙마다 근거가 된 결정 ID를 괄호로 붙인다.
- 결정이 이 파일의 내용을 바꾸면 같은 Pull Request에서 함께 고친다.
- 결정의 배경과 이유는 `records/07.decision`의 결정 기록에 있으므로 여기에 반복하지 않는다.

## 현재 규칙

### 제품 범위

- 제품은 생각이 발전하는 과정을 담은 Markdown 문서를 올려 두는 개인 아카이브다. 사용자는 소유자 1명이고, 로그인은 소유자만 한다 (TKIK001-D006).
- MVP(v0.9.1)에서는 팀 공유·팀 공간, 자기 가입과 승인 흐름, Synthesis, Smart Paste, 기존 Cut-line 5개를 만들지 않는다 (TKIK001-D006).
- 데이터는 공개되어도 되는 등급만 넣는다 (TKIK001-D006).
- 문서는 기본 비공개다. 소유자가 고른 문서만 공개하고, 공개 문서는 로그인 없이 읽기만 할 수 있다 (TKIK001-D005).
- 공개 범위 값은 `private`/`public`(DB `PRIVATE`/`PUBLIC`)이다. `team`은 쓰지 않는다. 범위를 바꾸면 파일을 옮긴다 (TKIK001-D005).

### 구조와 기술

- 화면은 React + TypeScript로 만든다 (TKIK001-D001).
- 화면은 Next.js 화면 서버로 따로 둔다. 브라우저가 보는 주소는 Next.js 하나이고, Next.js가 `/api/*`를 Spring Boot로 넘긴다. Spring Boot는 `/api/*` API만 제공한다 (TKIK001-D007).
- 로그인 유지는 서버 세션 쿠키로 한다. JWT는 쓰지 않는다 (TKIK001-D007).
- Markdown을 HTML로 바꾸고 정제하는 일은 Next.js에서만 한다. Spring Boot는 원문과 메타데이터만 준다 (TKIK001-D007).
- Node.js는 24 LTS를 쓴다. Next.js 버전은 구현을 시작할 때 최신 안정판으로 정한다 (TKIK001-D007).
- 백엔드는 Spring Boot 4.2.x와 Java 25 LTS를 쓴다 (TKIK001-D008).
- Spring Boot 빌드는 Gradle Kotlin DSL과 Gradle Wrapper로 한다. 서버에 Gradle을 따로 설치하지 않는다 (TKIK001-D012).
- 컨테이너(Next.js, Spring Boot, MySQL)는 Docker로 실행하고 Docker Compose 파일 하나로 관리한다 (TKIK001-D009).
- 컨테이너 안의 앱은 root가 아닌 사용자로 실행하고, 컨테이너 포트는 `127.0.0.1`에만 연다. `docker` 그룹에는 꼭 필요한 계정만 넣는다 (TKIK001-D009).

### 서버와 접속

- 개발과 테스트는 dell-debian에서, 파일럿 운영은 lenovo-debian에서 한다. 두 서버 사이의 소스 이동은 GitHub 저장소 `schware/aidev-TKIK001`을 거친다 (TKIK001-D002).
- 개발 서버에는 실제 파일럿 데이터를 넣지 않는다 (TKIK001-D002).
- 서버 접속 정보(주소, 계정), 실제 도메인, 포트 번호, 허용 IP는 저장소에 적지 않는다 (TKIK001-D002, TKIK001-D003).
- dell-debian의 Docker는 root 데몬으로 쓴다 (TKIK001-D010).
- dell-debian의 개발용 MySQL 데이터는 Docker named volume에 둔다. 지우고 다시 만들어도 되는 데이터로 다룬다 (TKIK001-D011).
- 파일럿 사용자는 DuckDNS 도메인과 전용 포트로 lenovo-debian에 접속한다. 등록한 IP만 허용한다 (TKIK001-D003).
- 외부로 열린 포트는 Next.js로 이어지고, Spring Boot와 MySQL은 `127.0.0.1`에 둔다 (TKIK001-D003, TKIK001-D007).
- v0.9.1 파일럿은 HTTP로 운영한다. HTTPS는 2027년 목표다 (TKIK001-D004).
- 쿠키의 `Secure` 여부는 설정값으로 두고, HTTP 운영 중에는 끈다. `HttpOnly`, `SameSite`, CSRF 방어, CSP는 그대로 적용한다 (TKIK001-D004).
