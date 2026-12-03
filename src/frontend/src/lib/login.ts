/** GitHub 로그인 시작 경로 (TKIK001-D013). 페이지 이동으로 연다. 성공하면 `/`, 거부되면 `/?login=denied`로 돌아온다. */
export const LOGIN_PATH = "/api/auth/oauth2/authorization/github";

/*
 * 로그인 뒤 원래 화면으로 돌아가기 (#38).
 * 서버의 callback·리디렉션은 고정 주소 그대로다(D013, SEC-04 열린 리디렉션 방지). 화면이 이 탭의 sessionStorage에
 * 경로를 적어 두었다가, 로그인 뒤 같은 사이트 안의 경로일 때만 옮겨 간다.
 */

const RETURN_KEY = "tkik001.returnTo";
/** 이 시간이 지난 기록은 버린다(로그인을 그만두고 한참 뒤 다른 로그인에서 엉뚱하게 옮겨 가지 않게). */
export const RETURN_TTL_MS = 10 * 60 * 1000;

/**
 * 로그인 뒤 옮겨 가도 되는 경로인지 본다. 같은 사이트의 화면 경로만 받는다.
 * `//다른-사이트`, `/\다른-사이트`, `http://…`, `javascript:` 같은 값, `/api/…`, 제어문자는 거부한다.
 *
 * @param path   후보 경로
 * @param origin 지금 사이트 주소 (예: `http://localhost:3000`)
 * @returns 옮겨 갈 경로(`/`로 시작, 경로+쿼리+해시). 안 되면 null
 */
export function safeReturnPath(path: unknown, origin: string): string | null {
  if (typeof path !== "string" || !path.startsWith("/") || path.startsWith("//") || path.startsWith("/\\")) return null;
  // 탭·줄바꿈 등 제어문자는 URL 해석이 지워 버려 검사를 피할 수 있다.
  if (Array.from(path).some((c) => c.charCodeAt(0) < 0x20 || c.charCodeAt(0) === 0x7f)) return null;
  let url: URL;
  try {
    url = new URL(path, origin);
  } catch {
    return null;
  }
  if (url.origin !== new URL(origin).origin) return null;
  if (url.pathname.startsWith("/api/") || url.pathname === "/login") return null;
  return `${url.pathname}${url.search}${url.hash}`;
}

/**
 * 로그인 뒤 돌아올 경로를 이 탭에 적어 둔다. 홈(`/`)이면 적지 않는다.
 *
 * @param path 지금 경로 (`location.pathname + location.search`)
 */
export function rememberReturnPath(path: string): void {
  const safe = safeReturnPath(path, window.location.origin);
  if (!safe || safe === "/") return;
  sessionStorage.setItem(RETURN_KEY, JSON.stringify({ path: safe, at: Date.now() }));
}

/**
 * 적어 둔 경로를 꺼내고 지운다. 오래됐거나 안전하지 않으면 null.
 *
 * @param now 지금 시각 (테스트용)
 * @returns 옮겨 갈 경로 또는 null
 */
export function takeReturnPath(now: number = Date.now()): string | null {
  const raw = sessionStorage.getItem(RETURN_KEY);
  if (raw === null) return null;
  sessionStorage.removeItem(RETURN_KEY);
  try {
    const v = JSON.parse(raw) as { path?: unknown; at?: unknown };
    if (typeof v.at !== "number" || now - v.at > RETURN_TTL_MS || now < v.at) return null;
    return safeReturnPath(v.path, window.location.origin);
  } catch {
    return null;
  }
}

/** 지금 화면을 적어 두고 GitHub 로그인으로 간다 (다시 로그인, #38). */
export function startLogin(): void {
  rememberReturnPath(`${window.location.pathname}${window.location.search}`);
  // Next.js 화면이 아니라 Spring Boot의 OAuth 시작 경로라 페이지 전체를 옮긴다(D013).
  // eslint-disable-next-line @next/next/no-location-assign-relative-destination
  window.location.assign(LOGIN_PATH);
}
