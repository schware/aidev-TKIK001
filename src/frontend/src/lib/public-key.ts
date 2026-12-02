/**
 * 공개 문서 주소 `/p/{slug}-{id}`에서 id를 꺼낸다 (TKIK001-D016).
 *
 * id는 UUID 앞 8자리(소문자 16진수) 또는 전체 UUID(36자)다. slug는 장식이라 보지 않는다.
 * 판단(공개 여부, 정식 주소)은 Spring Boot가 한다. 여기서는 모양만 본다.
 */

const FULL_UUID = /(?:^|-)([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})$/;
const SHORT_ID = /(?:^|-)([0-9a-f]{8})$/;

/**
 * 주소의 key(`/p/` 뒤)에서 API에 보낼 id를 꺼낸다.
 *
 * @param key 예: `ai-notes-3f2a9c1b`, `3f2a9c1b`, `query-tuning-<uuid>`
 * @returns id. 모양이 맞지 않으면 null (화면은 404)
 */
export function idFromKey(key: string): string | null {
  const full = FULL_UUID.exec(key);
  if (full) return full[1];
  const short = SHORT_ID.exec(key);
  return short ? short[1] : null;
}

/**
 * 요청 주소를 정식 주소로 안내(301)해야 하는지 본다.
 *
 * @param requestPath   요청 경로. 예: `/p/old-title-3f2a9c1b`
 * @param canonicalPath API가 준 정식 경로. 예: `/p/new-title-3f2a9c1b`
 * @returns 다르면 true
 */
export function needsRedirect(requestPath: string, canonicalPath: string): boolean {
  return requestPath !== canonicalPath;
}
