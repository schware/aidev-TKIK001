/**
 * 화면에 보일 날짜·시각 (#25: 목록은 상대 시각, 문서 화면은 정확한 시각).
 *
 * 서버는 UTC로 저장하고(DOC-07) ISO 문자열로 준다. 여기서는 실행하는 곳(브라우저)의 지역 시각으로 바꾼다.
 */

const MINUTE = 60_000;
const HOUR = 60 * MINUTE;
const DAY = 24 * HOUR;

function pad(n: number): string {
  return n < 10 ? `0${n}` : String(n);
}

/**
 * 정확한 시각. 예) `2026-12-02 21:14`
 *
 * @param iso 서버가 준 시각 (ISO 8601)
 * @returns 지역 시각 문자열. 해석할 수 없으면 빈 문자열
 */
export function exactTime(iso: string): string {
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return "";
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

/**
 * 상대 시각. 예) `방금`, `5분 전`, `3시간 전`, `어제`, `4일 전`, `11월 28일`, `2025년 11월 28일`
 *
 * @param iso 서버가 준 시각 (ISO 8601)
 * @param now 지금 (밀리초). 테스트에서 고정하려고 받는다
 * @returns 상대 시각 문자열. 해석할 수 없으면 빈 문자열
 */
export function relativeTime(iso: string, now: number): string {
  const d = new Date(iso);
  const t = d.getTime();
  if (Number.isNaN(t)) return "";
  const diff = now - t;
  if (diff < MINUTE) return "방금";
  if (diff < HOUR) return `${Math.floor(diff / MINUTE)}분 전`;

  const today = new Date(now);
  today.setHours(0, 0, 0, 0);
  const days = Math.round((today.getTime() - new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime()) / DAY);
  if (days <= 0) return `${Math.floor(diff / HOUR)}시간 전`;
  if (days === 1) return "어제";
  if (days < 7) return `${days}일 전`;
  if (d.getFullYear() === today.getFullYear()) return `${d.getMonth() + 1}월 ${d.getDate()}일`;
  return `${d.getFullYear()}년 ${d.getMonth() + 1}월 ${d.getDate()}일`;
}
