# 로그인 화면 추가와 새 시안(stitch_tkik001) 반영 (이슈 #30)

- 작성: 2026-12-03, AI Agent (claude_code), drafted_by: ai_agent
- 기준: `main` `70c5540` (PR #29 merge 뒤) + 작업 트리 변경
- 시안: `docs/design/stitch_tkik001/` (Sun&Moon 2026-12-03). 디자인 시스템 문서는 첫 시안 `stitch_ui/`와 같다
- 관련 결정: TKIK001-D003, D004, D013, D014, D016, D017, D020, D022, D030

## 1. 정한 것 (Sun&Moon, 2026-12-03)

- 새 시안 기준으로 진행, 시안 폴더는 `stitch_tkik001/` 하나로(첫 시안 `stitch_ui/` 삭제).
- 로그인이 거부되면(서버는 `/?login=denied`로 보냄, 서버 설정은 그대로) 홈이 `/login?login=denied`로 넘긴다(A안).

## 2. 바꾼 것

| 시안 | 반영 |
|---|---|
| 로그인 화면(github_oauth_api_auth) | `/login` 신설. 로고·이름, "소유자 인증" 상자, GitHub 로그인 버튼(OAuth 경로로 페이지 이동, 바뀌지 않음), 거부 안내, 안내 세 줄(D013 OAuth 경로, D014 서버 메모리 세션, D003·D004 IP 허용·HTTP), 공개 아카이브로 돌아가기. 설정 변수 이름(`BOOTSTRAP_ADMIN_GITHUB_ID`)은 방문자에게 보이지 않게 "등록된 소유자의 GitHub 계정"으로 씀 |
| 머리글·로그인 필요 안내의 로그인 | `/login`으로 |
| 편집기 slug 미리보기 | 저장한 문서에 "공개하면(예상): /p/…". 새 문서는 id가 없어 보이지 않음 |
| 편집기 문구 | "(최대 6개 · 대소문자 보존)", "Markdown 원문 (Front Matter는 서버가 만듦)", 테이블 이름 후보 안내 |
| 공개 Tag "전체 (n)" | `TagCloud`에 `all` 칩 |
| (함께) 새 문서·편집 폼 초기화 버그 | Next.js가 최근 화면을 입력값째 보존해 새 문서 저장 뒤에도 값이 남던 문제. 새 문서는 저장 성공 시 폼 `key`를 바꿔 비우고, 편집은 `key=uuid:version`. PR #29 merge 뒤에 고쳐 여기에 넣음 |

반영하지 않은 것(앞 증거 `2026-12-03-d25-ui-polish.md`와 같은 이유): 서버 원본 경로, "ATOMIC_MOVE · SnakeYAML 1.2 · Git 커밋 완료" 상태, 관리 화면 고정 문구(저장 루트 등), 공개 화면 머리글 검색창.

## 3. 확인 (2026-12-03, dell-debian)

| 확인 | 결과 |
|---|---|
| `tsc --noEmit`, `eslint .` | 통과 |
| `npm test` | 10개 파일, 40개 통과 (#25 뒤 32개 + 폼 초기화 1 + slug 3 + 로그인 화면 3 + 홈 거부 넘김 1) |
| slug 규칙 | 서버 `PublicDocumentKeysTest`와 같은 사례로 확인 |
| Docker (nginx 경유) | `/`, `/login`, `/login?login=denied`, `/p`, `/documents/new` 모두 200. `/login`에 CSP 헤더 있음 |

## 4. 남은 것

- 브라우저 확인(Sun&Moon): 로그인 화면, 거부 안내(소유자가 아닌 GitHub 계정으로 시험하거나 `/login?login=denied`를 직접 열어 봄), 폼 초기화, slug 미리보기.
