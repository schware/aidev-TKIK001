import { ApiError, type DocumentTypeDef } from "./api";

/** Tag 최대 개수 (DOC-05). 서버도 같은 규칙으로 거부한다. */
export const MAX_TAGS = 6;

/** 공개할 때 보여 줄 확인 문장 (STO-03) */
export const PUBLISH_CONFIRM =
  "이 문서를 공개합니다.\n로그인하지 않은 사람도 공개 주소로 제목·요약·Tag·본문을 읽을 수 있습니다.\n계속할까요?";

/** 코드가 `query`인 유형만 쿼리 전용 동작(테이블 이름 후보, .sql 불러오기)을 한다 (TKIK001-D033 결론 4) */
export const QUERY_TYPE = "query";

/** 색·아이콘이 따로 있는 유형 (기본 4개). 다른 유형은 기본 색·문서 아이콘이다(TKIK001-D033 결론 8). */
export const STYLED_TYPES: readonly string[] = ["thought", "design", "decision", "query"];

/**
 * 유형별 색 클래스. 기본 4개만 돌려준다. 사람이 만든 코드가 CSS Module의 다른 클래스 이름(`small`, `danger` 등)과
 * 같아도 그 모양이 붙지 않게 한다.
 *
 * @param styles CSS Module
 * @param code   유형 코드
 * @returns 클래스 이름. 없으면 빈 문자열
 */
export function typeClass(styles: Readonly<Record<string, string>>, code: string): string {
  return STYLED_TYPES.includes(code) ? (styles[code] ?? "") : "";
}

/**
 * 유형 표시 이름. 목록에 없으면 코드 그대로 보인다.
 *
 * @param types 유형 목록 (받기 전이면 null)
 * @param code  유형 코드
 * @returns 표시 이름
 */
export function typeName(types: readonly DocumentTypeDef[] | null, code: string): string {
  return types?.find((t) => t.code === code)?.displayName ?? code;
}

/**
 * 유형의 본문 틀. 목록에 없으면 빈 틀.
 *
 * @param types 유형 목록
 * @param code  유형 코드
 * @returns 본문 틀
 */
export function templateOf(types: readonly DocumentTypeDef[] | null, code: string): string {
  return types?.find((t) => t.code === code)?.bodyTemplate ?? "";
}

/**
 * 폼에서 고를 수 있는 유형 (TKIK001-D033 결론 2, 검토 R-4).
 * 사용 중(`Y`) 유형에 더해, 고치는 문서의 지금 유형은 사용 중지여도 남긴다(저절로 다른 유형으로 바뀌지 않게).
 *
 * @param types   유형 목록 (순서대로)
 * @param current 고치는 문서의 지금 유형. 새 문서면 undefined
 * @returns 고를 수 있는 유형
 */
export function selectableTypes(types: readonly DocumentTypeDef[], current?: string): DocumentTypeDef[] {
  return types.filter((t) => t.useYn === "Y" || t.code === current);
}

/**
 * 새 문서의 기본 유형: 사용 중 유형 중 순서가 가장 앞인 것 (검토 R-3).
 *
 * @param types 유형 목록 (순서대로)
 * @returns 유형 코드. 고를 수 있는 유형이 없으면 빈 문자열
 */
export function defaultTypeCode(types: readonly DocumentTypeDef[]): string {
  return types.find((t) => t.useYn === "Y")?.code ?? "";
}

/**
 * Tag 개수를 검사한다 (TKIK001-D017 답 1).
 *
 * @param tags 지금 Tag 목록
 * @returns 초과하면 안내 문장, 괜찮으면 null
 */
export function tagLimitMessage(tags: readonly string[]): string | null {
  if (tags.length <= MAX_TAGS) return null;
  return `Tag는 ${MAX_TAGS}개까지만 저장됩니다. 지금 ${tags.length}개입니다. ${tags.length - MAX_TAGS}개를 지워 주세요.`;
}

/**
 * Tag 목록에 새 Tag를 더한다. 대소문자를 무시하고 이미 있으면 더하지 않는다(서버 규칙과 같음).
 *
 * @param tags 지금 Tag 목록
 * @param tag  더할 Tag (앞뒤 공백은 지운다)
 * @returns 새 목록. 더할 것이 없으면 같은 목록
 */
export function addTag(tags: readonly string[], tag: string): string[] {
  const t = tag.trim();
  if (!t || tags.some((x) => x.toLowerCase() === t.toLowerCase())) return [...tags];
  return [...tags, t];
}

/**
 * 본문에서 ```` ```sql ```` 블록 안의 쿼리만 모은다. 테이블 이름 후보를 찾을 때 쓴다.
 *
 * @param body 본문 Markdown
 * @returns 쿼리들을 줄바꿈과 `;`로 이은 문자열. 없으면 빈 문자열
 */
export function extractSqlBlocks(body: string): string {
  const blocks: string[] = [];
  const re = /```sql[^\n]*\n([\s\S]*?)```/gi;
  for (let m = re.exec(body); m !== null; m = re.exec(body)) {
    if (m[1].trim()) blocks.push(m[1].trim());
  }
  return blocks.join(";\n");
}

/**
 * API 오류를 화면에 보여 줄 한국어 문장으로 바꾼다 (TKIK001-D026).
 *
 * - `index_dirty`: 파일(원본)은 저장됐지만 목록·검색에 아직 반영되지 않았다. Re-index로 고친다.
 * - `reconcile_required`: 되돌리기까지 실패해 파일 위치와 목록이 어긋났다. 사람이 확인해야 한다.
 *
 * @param err 잡은 오류
 * @returns 화면 문장
 */
export function apiErrorMessage(err: unknown): string {
  if (err instanceof ApiError) {
    if (err.error === "index_dirty") {
      return "파일은 저장됐지만 목록·검색에 아직 반영되지 않았습니다. 다시 저장하지 마시고 Re-index로 반영해 주세요(서버 log: INDEX_DIRTY).";
    }
    if (err.error === "reconcile_required") {
      return "작업이 실패했고 되돌리기도 실패했습니다. 파일 위치와 목록이 어긋났을 수 있습니다. 서버 log의 RECONCILE_REQUIRED를 확인해 주세요.";
    }
    if (err.error === "storage_error") return "파일을 읽거나 쓰지 못했습니다. 서버 log를 확인해 주세요.";
    if (err.status === 401) return "로그인이 끝났습니다. 다시 로그인해 주세요.";
    // 문서 유형 (TKIK001-D033)
    if (err.message === "type is not in use") return "사용 중지된 유형입니다. 다른 유형을 고르거나 관리 화면에서 다시 사용으로 바꿔 주세요.";
    if (err.message === "type is not registered") return "없는 유형입니다. 화면을 새로 고친 뒤 다시 골라 주세요.";
    if (err.error === "type_exists") return "같은 코드의 유형이 이미 있습니다(사용 중지 유형 포함). 그 유형을 다시 사용으로 바꿔 주세요.";
  }
  return err instanceof Error ? err.message : String(err);
}
