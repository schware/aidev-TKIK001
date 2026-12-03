# Current State

이 파일에는 이 프로젝트에만 적용하는, 지금 유효한 규칙을 적는다. 공통 규칙은 `.framework/specification/`에 있으므로 여기에 반복하지 않는다.

- 규칙마다 근거가 된 결정 ID를 괄호로 붙인다.
- 결정이 이 파일의 내용을 바꾸면 같은 Pull Request에서 함께 고친다.
- 결정의 배경과 이유는 `records/07.decision`의 결정 기록에 있으므로 여기에 반복하지 않는다.

## 현재 규칙

- 공개 문서 주소는 `/p/{slug}-{id}`다. `id`는 UUID 앞 8자리(공개 문서끼리 겹치면 나중 문서는 전체 UUID), `slug`는 제목에서 영문 소문자·숫자만 남긴 ASCII다. API는 `GET /api/public/documents/{id}`이고 비공개·없음은 같은 404다 (TKIK001-D016).
- 문서 유형은 DB 공통코드(`document_types`: 코드, 표시 이름, 본문 틀, 순서, `use_yn`)이고 소유자가 관리 화면에서 추가·수정한다. 지우지 않고 `use_yn = 'N'`으로 사용 중지·`'Y'`로 되살린다. 코드는 영문 소문자로 시작, 영문 소문자·숫자·하이픈, 30자까지이며 만든 뒤 바꾸지 않는다. 파일과 DB는 같은 소문자 코드이고 `documents.type`은 FK다. 사용 중지 유형은 새 문서·다른 유형에서 바꾸기에 쓸 수 없고, 그 유형의 문서는 그대로 보이고 고칠 수 있다. Re-index는 표에 없는 유형 코드를 자동 등록하고 보고서에 알린다. 기본 4개(`thought`, `design`, `decision`, `query`)도 특별 취급하지 않는다 (TKIK001-D033).
- 쿼리는 md 본문의 ` ```sql ` 블록으로 보관하고 `.sql` 파일을 따로 받지 않는다. 쿼리 전용 동작(테이블 이름 후보, `.sql` 불러오기)은 유형 코드가 `query`일 때만 한다 (TKIK001-D017, D033).
- 문서는 화면에서 유형을 골라 입력하고, 유형의 본문 틀이 본문에 들어간다. Front Matter(YAML)는 서버가 만든다 (TKIK001-D017, D033).
- Tag는 `_`와 `.`를 허용하고 대소문자를 입력한 그대로 저장한다. `.`로 시작·끝나거나 `..`가 든 Tag는 거부한다. 중복은 대소문자를 무시하고 비교한다. 최대 6개이며 넘으면 저장을 거부하고 화면에서 지우도록 안내한다. Tag를 LIKE로 찾을 때는 `_`·`%`를 반드시 이스케이프한다 (TKIK001-D017).
- 쿼리 문서에서 뽑은 테이블·뷰 이름(`SCHEMA.TABLE` 포함)은 Tag 후보로만 보여 주고, 사용자가 골라 넣는다. 외부 AI로 요약하지 않는다. 쿼리 문서 공개는 다른 문서와 같다 (TKIK001-D017).
- 코드는 `/srv/projects/aidev-tkik001`, 데이터는 `/srv/data/aidev-tkik001`(`contents/`, `run/`, `config/`)에 둔다(개발, dell-debian). 운영(lenovo-debian)은 코드 `/srv/projects/tkik001`, 데이터 `/srv/data/tkik001`이고 다른 것은 `.env`의 `ARCHIVE_DATA_DIR`뿐이다 (TKIK001-D032). 데이터는 코드 저장소 밖에 두고 컨테이너에 bind mount한다. `contents/` 소유자는 uid·gid 10001이다. 백업·복구 스크립트는 코드 저장소에 둔다 (TKIK001-D018).
- Front Matter는 SnakeYAML Engine(YAML 1.2)으로 만들고 읽는다. Alias·Anchor·모르는 필드·중복 키를 거부한다 (TKIK001-D019).
- 쿼리의 테이블 이름 후보는 서버 안에서 JSqlParser로 뽑는다. 해석에 실패하면 후보 없이 저장은 그대로 한다 (TKIK001-D020).
- Markdown 렌더링·정제는 Next.js의 react-markdown + remark-gfm + rehype-sanitize + rehype-highlight로만 한다. 생 HTML은 그리지 않고, 렌더링 컴포넌트 하나를 모든 화면이 같이 쓴다 (TKIK001-D021).
- 화면 스타일은 공통 CSS 변수와 CSS Modules로 직접 쓴다. UI 라이브러리·CSS 프레임워크는 쓰지 않는다 (TKIK001-D022).
- Next.js 테스트는 Vitest + Testing Library + jsdom으로 컨테이너 안에서 돌린다 (TKIK001-D023).
- 비로그인 방문자에게 공개 문서 목록(`/p`)·Tag 모아보기·검색을 연다. 비로그인 API는 GET만, 모든 쿼리에 `scope = 'PUBLIC'`을 DB 조회 단계에 건다. 비공개 문서의 개수·Tag가 드러나지 않게 한다 (TKIK001-D024).
- 검색은 제목·요약·Tag Full-text(ngram)다. 서버가 검색어를 단어로 나눠 명령 글자를 지우고 단어마다 `+"단어"`로 바꾼다. 2글자 미만 단어는 빼고, 100자·5단어 상한. 앱 로그와 nginx 접근 로그에는 쿼리 문자열(검색어)을 남기지 않는다. nginx 오류 로그에는 오류가 난 요청의 요청 줄(쿼리 포함)이 남는다(rate limit 초과, 502·504 등, Sun&Moon 수용) (TKIK001-D025 정정, D031 정정).
- 저장 실패 상태(`INDEX_DIRTY`, `RECONCILE_REQUIRED`, `GIT_DIRTY`)는 따로 저장하지 않는다. 응답을 `index_dirty`·`reconcile_required`로 구분하고 ERROR log를 남기며, Re-index로 고친다. 관리 상태는 볼 때 계산한다 (TKIK001-D026).
- 같은 문서의 쓰기는 JVM 안의 문서별 잠금 + DB 버전 검사로 하나만 성공한다. 전체 작업(Re-index)은 유지보수 잠금을 쓴다. backend는 한 인스턴스만 실행한다 (TKIK001-D026, D014).
- Git은 서버 안의 변경 이력으로만 쓴다(`contents/`). 원격 저장소·push·백업 Timer는 없고 문서를 외부에 올리지 않는다. 디스크 고장 위험은 받아들인다 (TKIK001-D027).
- 저장마다 앱이 컨테이너의 `git` 명령을 `ProcessBuilder`(셸 없음, 인자 배열, 시간 제한, 설정 격리)로 실행해 관리 경로만 고정 메시지(`<동작> <UUID>`)로 commit한다. commit 실패는 저장 실패가 아니다 (TKIK001-D028, D026).
- Re-index는 소유자가 관리 화면(`/admin`)에서 누를 때만 실행한다. 유지보수 잠금 안에서 모든 파일을 먼저 검사하고, 통과하면 파일 기준으로 색인을 교체한다(파일 없는 행은 지우고 보고서에 남김). 실패하면 색인을 바꾸지 않는다 (TKIK001-D029).
- 계정 DB는 백업하지 않는다. 색인은 Re-index, 소유자 계정은 bootstrap, 감사 기록은 Git 이력으로 다시 얻는다 (TKIK001-D029).
- 로그인 시작·callback 경로는 두 겹으로 제한한다(429): nginx가 IP당 1분 20번(`limit_req`, burst 5), 앱 필터가 전체 기준 1분 30번. 앱 필터는 원문 URI가 아니라 디코딩·정규화된 경로로 비교한다 (TKIK001-D030, D031).
- 브라우저와 Next.js 사이에 nginx를 둔다. 외부 전용 포트는 nginx만 열고 Next.js·Spring Boot·MySQL은 `127.0.0.1`에만 연다. IP 허용 목록은 nginx `allow`/`deny all`이고, 저장소 밖 `/srv/data/aidev-tkik001/config/nginx/allow.conf`에 둔다. IP가 바뀌면 Runbook대로 손으로 고치고 `nginx -t` → `nginx -s reload` 한다 (TKIK001-D031).
- nginx는 앱이 쓰는 전달 헤더(`X-Forwarded-For`, `X-Forwarded-Proto`, `X-Real-IP`)를 접속 정보로 다시 쓰고, 위험한 전달 헤더(`X-Forwarded-Host`, `X-Forwarded-Port`, `Forwarded`, `X-Forwarded-Prefix`, `X-Forwarded-Server`, `X-Forwarded-Ssl`, `X-Original-URL`, `x-middleware-subrequest`)는 비운다. 그 밖의 헤더는 그대로 넘어간다. 앱은 전달 헤더를 믿지 않는다(`forward-headers-strategy: none`). 보안 헤더(CSP 등)는 nginx가 아니라 Next.js가 낸다 (TKIK001-D031).
- Next.js는 모든 화면에 실용 CSP(외부 스크립트·iframe·플러그인·외부 폼 차단, 인라인 스크립트·외부 https 이미지 허용)와 `nosniff`, `Referrer-Policy`를 낸다 (TKIK001-D030).
- `high` 위험 변경의 독립 AI 검토는 작성 세션이 아닌 새 세션에서 받는다. 검토 안내서는 `docs/reviews/`에 둔다 (TKIK001-D030, 00.common §12.3).
- 운영(lenovo-debian) 배포: 설치된 root Docker 데몬을 쓰고, MySQL 데이터는 Docker named volume에 둔다(`down -v` 금지). 서버가 GitHub `main`을 읽기 전용 deploy key로 받아 그곳에서 `docker compose build`한다. lenovo에서는 코드를 고치거나 push하지 않는다. 절차는 `docs/deploy/lenovo-debian.md` (TKIK001-D032).
- log는 4개 서비스(backend, frontend, nginx, MySQL) 모두 `${ARCHIVE_DATA_DIR}/logs/<서비스>/`에 날짜(UTC)별 파일로 남기고 표준 출력에도 낸다. 기본 10일 보관, 서비스마다 1 GB를 넘으면 오래된 파일부터 지운다(`.env`로 바꿈). 소유자 계정 그룹만 읽는다. 백업하지 않는다. MySQL 전체 쿼리 log는 켜지 않는다. nginx가 요청 번호를 만들어 접근 log와 backend log에 같이 남긴다 (TKIK001-D034).
- 새 기능·API는 설계 문서에 시스템 log(남기는 것·남기지 않는 것)와 감사 기록(남기는지, 아니면 이유)을 정한 뒤 구현한다. issue 초안의 "먼저 정할 것"·"완료 조건"에 log·감사 항목을 넣는다. 배포 등 운영으로 넘어가기 전에 log 위치·보관·보는 방법과 감사 기록 범위를 확인하고, 정해지지 않았으면 멈춘다. 운영에 대해 물으면 지금 상태와 운영에 부족한 점을 함께 답한다 (TKIK001-D035).
