/**
 * API가 401을 돌려준 것을 알리는 작은 통로 (#38). `api.ts`가 알리고 `session.ts`가 듣는다.
 * 두 파일이 서로 가져오지 않게 따로 둔다.
 */

type Listener = (path: string) => void;
const listeners = new Set<Listener>();

/**
 * 401을 들을 함수를 등록한다.
 *
 * @param listener 401이 난 API 경로(쿼리 없이)를 받는다
 * @returns 등록 해제 함수
 */
export function onUnauthorized(listener: Listener): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

/**
 * 401이 났다고 알린다.
 *
 * @param path API 경로. 쿼리 문자열(검색어)은 넣지 않는다
 */
export function notifyUnauthorized(path: string): void {
  listeners.forEach((l) => l(path));
}
