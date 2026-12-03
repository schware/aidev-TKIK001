# 문서 유형을 관리 화면에서 추가·관리 (이슈 #35)

- 작성: 2026-12-03, AI Agent (claude_code), drafted_by: ai_agent
- 기준: `main` `663f71b` (PR #34 merge 뒤) + 작업 트리 변경
- 관련 결정: TKIK001-D033 (decided, Sun&Moon 2026-12-03), D017 결론 1·2 조정, D029 (Re-index)
- 독립 AI 검토: **아직 안 함.** D033은 확정된 D017의 효력을 바꾸므로 00.common §12.3 대상이다.

## 1. 바꾼 것

| 부분 | 내용 |
|---|---|
| DB | `V3__document_types.sql`: 표 `document_types`(코드 `utf8mb4_bin`, 코드 모양 CHECK `REGEXP_LIKE`, `use_yn` CHECK, 순서 0~9999), 기본 4개(이전 화면의 이름·틀 그대로), `documents.type` CHECK 제거 → 소문자 → FK |
| backend | enum `DocumentType` → 엔티티(`document_types`). `DocumentTypeService`(목록·추가·수정·저장 검사·Re-index 등록), `DocumentTypeController`(`/api/document-types` GET·POST·PUT, 삭제 없음). 저장 검사: 표에 없으면 400 `type is not registered`, 사용 중지 유형은 지금 유형 그대로일 때만(아니면 400 `type is not in use`). Front Matter 읽기는 코드 모양만. Re-index는 모르는 유형을 교체 트랜잭션 안에서 먼저 등록하고 보고서 `registeredTypes`. 공개 응답에 `typeName` |
| frontend | 유형 목록을 API에서 받음(`lib/document-types.ts`). 폼: 사용 중 유형 + 지금 유형, 기본 유형 = 사용 중 중 맨 앞, 본문 틀은 API 값, `.sql` 불러오기는 `query` 사용 중일 때만 유형 변경, 틀에 빈 sql 블록이 없으면 끝에 붙임. 거르기·목록·미리보기 패널은 API 이름. 공개 화면은 `typeName`. 관리 화면에 "문서 유형"(목록·추가·고치기·사용 중지·다시 사용)과 Re-index 보고서의 "새로 등록한 유형" |
| 문서 | D017 "유형 관리 조정" 절, `current-state.md`, `docs/design/backend.md`·`frontend.md`, 명세 Master DOC-04·DOC-08·C-40, Tech §2.2·§2.4 |

## 2. 검토에서 찾은 것의 처리 (D033 R-1~R-10)

| # | 처리 | 확인 |
|---|---|---|
| R-1 파일 검사는 DB를 못 봄 | `DocumentRules.checkTypeCode`(모양만) | `FrontMatterCodecTest.t17`, `FileDbValueConversionTest.d033_*` |
| R-2 틀에서 sql 블록을 지우면 쿼리 사라짐 | `wrapSql`이 블록이 없으면 끝에 붙임 | `import.test.ts`, `DocumentForm.test.tsx` |
| R-3 기본 유형이 사용 중지일 때 | 사용 중 유형 중 맨 앞 | `lib.test.ts`, `DocumentForm.test.tsx` |
| R-4 사용 중지 유형 문서 고치기 | 화면은 지금 유형을 남김, 서버는 바꾸기만 거부 | `DocumentTypeTest.documentOfTypeNotInUseCanBeEditedButNotMovedIntoIt`, `DocumentForm.test.tsx` |
| R-5 대소문자 무시 정렬 | `utf8mb4_bin` + CHECK. MySQL 8.4 CHECK에서 `REGEXP_LIKE` 쓸 수 있음(D033의 가정 → 확인됨) | `DocumentTypeTest.databaseRejectsBadCodeAndUnknownDocumentType` |
| R-6 migration 중간 실패 | dell 개발 DB에서 먼저 실행 | 아래 3절 |
| R-7 거르기 목록 | 사용 중 + 문서가 있는 유형 | 코드 (`documents/page.tsx` `filterTypes`) |
| R-8 공개 화면 이름 | `typeName`, 사용 중지여도 그대로 | `DocumentTypeTest.publicResponsesCarryDisplayNameEvenWhenTypeNotInUse` |
| R-9 검사 실패 때 등록 | 교체 트랜잭션 안에서만 등록 | `DocumentTypeTest.reindexDoesNotRegisterTypeWhenAnyFileFailsCheck` |
| R-10 독립 검토 | 남음 | - |

## 3. 확인 결과 (AI Agent, 2026-12-03, dell-debian)

| 확인 | 결과 |
|---|---|
| Spring Boot 전체 테스트 | 241개 통과 (`gradle.sh --with-docker test`) |
| 보안 모음 | 142개 통과 (`securityTest`, `DocumentTypeTest` 포함) |
| Next.js | `tsc --noEmit`, `eslint` 통과, 테스트 58개 통과 |
| 개발 DB migration | v2 → v3 적용(21.5초). 기존 문서 5개 `THOUGHT 2·DESIGN 1·DECISION 1·QUERY 1` → 소문자. `document_types` 4행, 한글 이름 정상, `query` 틀 34바이트 |
| 기동 | 컨테이너 4개 healthy |
| 공개 API | `GET /api/public/documents` 응답에 `"type":"thought","typeName":"생각"` |
| 비로그인 | `GET /api/document-types` → 401 |

브라우저 확인(관리 화면에서 유형 추가 → 새 문서에서 고르기, 사용 중지·다시 사용)은 로그인이 필요해 Sun&Moon이 한다(미확인).

## 4. 정한 것 (화면, 결정 기록 없음)

| 질문 | 답 (AI Agent 제안, Sun&Moon 확인 전) |
|---|---|
| 유형 관리 위치 | `/admin` 아래 "문서 유형" 칸 (새 메뉴 없음) |
| 순서를 비우고 추가하면 | 맨 뒤(가장 큰 순서 + 10) |
| 사용 중지 유형 표시 | 관리 목록은 흐리게 "사용 중지", 폼에서는 지금 유형일 때만 "· 사용 중지" |
| 오류 문장 | 사용 중지 유형으로 저장, 없는 유형, 같은 코드 추가는 한국어 안내 |

## 5. lenovo 반영 때

- 새 버전 반영(Runbook 5절) 때 migration V3가 자동으로 돈다. 문서 표의 유형 값이 소문자로 바뀐다. md 파일은 바뀌지 않는다.
- 되돌리기(Runbook 6절): V3 이후에서 이전 코드로 되돌리면 Flyway 검사와 enum이 맞지 않아 기동하지 않는다(가정, 시험 안 함). 되돌려야 하면 먼저 알린다.
