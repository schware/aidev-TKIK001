/**
 * 공개 주소 미리보기 (TKIK001-D016, #30). 서버 `PublicDocumentKeys`와 같은 규칙이다.
 * 실제 주소는 서버가 정한다. 짧은 id가 다른 공개 문서와 겹치면 서버는 전체 UUID를 쓰므로, 화면에서는 "예상"으로만 보인다.
 */

/** slug 최대 길이 (서버 `SLUG_MAX_LENGTH`와 같음) */
export const SLUG_MAX_LENGTH = 60;

/**
 * 제목에서 ASCII slug를 만든다. 영문 소문자·숫자만 남기고 나머지는 하이픈 하나로 바꾼다.
 *
 * @param title 문서 제목
 * @returns slug. 남는 글자가 없으면 빈 문자열
 */
export function slugOf(title: string | null | undefined): string {
  if (!title) return "";
  let out = "";
  for (const c of title.toLowerCase()) {
    if ((c >= "a" && c <= "z") || (c >= "0" && c <= "9")) out += c;
    else if (out.length > 0 && !out.endsWith("-")) out += "-";
  }
  return out.slice(0, SLUG_MAX_LENGTH).replace(/-+$/, "");
}

/**
 * 공개했을 때의 주소(예상). 예) `/p/sql-tuning-join-4a8e91c2`
 *
 * @param title 문서 제목
 * @param uuid  문서 UUID
 * @returns 주소. slug가 비면 `/p/{id}`
 */
export function expectedPublicPath(title: string, uuid: string): string {
  const slug = slugOf(title);
  const id = uuid.slice(0, 8);
  return `/p/${slug ? `${slug}-${id}` : id}`;
}
