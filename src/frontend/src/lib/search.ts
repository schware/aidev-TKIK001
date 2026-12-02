/**
 * 검색창 안내 (TKIK001-D025). 판단은 서버가 하고, 화면은 미리 알려 주기만 한다.
 */

/** 검색 단어 최소 글자 수 (MySQL ngram 2글자) */
export const MIN_WORD = 2;

/** 검색창 아래에 보여 줄 안내 */
export const SEARCH_HINT = "제목·요약·Tag에서 찾습니다. 2글자 이상 단어, 여러 단어는 모두 들어간 문서만 나옵니다. 본문은 찾지 않습니다.";

/** 서버가 검색어를 거부했을 때(400) 보여 줄 안내 */
export const SEARCH_REJECTED = "검색어를 확인해 주세요. 2글자 이상 단어로, 100자·5단어까지 찾을 수 있습니다.";

/**
 * 서버에 보내기 전에 검색어를 본다.
 *
 * @param q 검색어
 * @returns 모든 단어가 1글자면 안내 문장, 괜찮으면 null
 */
export function searchWarning(q: string): string | null {
  const words = q.trim().split(/\s+/).filter(Boolean);
  if (words.length === 0) return null;
  return words.every((w) => [...w.replace(/[+\-<>()~*"@]/g, "")].length < MIN_WORD)
    ? `검색어는 ${MIN_WORD}글자 이상 단어가 필요합니다.`
    : null;
}
