/**
 * 저장하지 못한 문서 입력을 이 탭에 잠깐 보관한다 (#38, Sun&Moon 2026-12-03: sessionStorage).
 *
 * 로그인이 끝나 저장이 401로 실패했을 때만 쓴다. 탭을 닫으면 사라진다. 서버로 보내지 않고 log에도 남기지 않는다.
 * 다시 로그인한 뒤 같은 편집 화면에서 "불러올까요?"로 되살리고, 저장에 성공하거나 버리면 지운다.
 */

/** 보관하는 값 */
export type Draft = {
  title: string;
  type: string;
  summary: string;
  tags: string[];
  body: string;
  /** 보관한 시각 (ISO-8601) */
  savedAt: string;
};

/**
 * 보관 이름. 고치던 문서는 UUID, 새 문서는 `new`.
 *
 * @param uuid 문서 UUID. 새 문서면 null
 * @returns sessionStorage 이름
 */
export function draftKey(uuid: string | null): string {
  return `tkik001.draft.${uuid ?? "new"}`;
}

/**
 * 보관한다. 브라우저 저장소가 꽉 찼으면 보관하지 못하고 false.
 *
 * @param uuid  문서 UUID. 새 문서면 null
 * @param draft 입력 값
 * @returns 보관했으면 true
 */
export function saveDraft(uuid: string | null, draft: Omit<Draft, "savedAt">): boolean {
  try {
    sessionStorage.setItem(draftKey(uuid), JSON.stringify({ ...draft, savedAt: new Date().toISOString() }));
    return true;
  } catch {
    return false;
  }
}

/**
 * 보관한 원문(JSON 문자열)을 읽어 값으로 바꾼다. 모양이 다르면 null.
 *
 * @param raw sessionStorage 값
 * @returns 보관한 입력 또는 null
 */
export function parseDraft(raw: string | null): Draft | null {
  if (!raw) return null;
  try {
    const v = JSON.parse(raw) as Partial<Draft>;
    if (
      typeof v.title !== "string" ||
      typeof v.type !== "string" ||
      typeof v.summary !== "string" ||
      typeof v.body !== "string" ||
      typeof v.savedAt !== "string" ||
      !Array.isArray(v.tags) ||
      !v.tags.every((t) => typeof t === "string")
    ) {
      return null;
    }
    return v as Draft;
  } catch {
    return null;
  }
}

/**
 * 지운다.
 *
 * @param uuid 문서 UUID. 새 문서면 null
 */
export function clearDraft(uuid: string | null): void {
  sessionStorage.removeItem(draftKey(uuid));
}
