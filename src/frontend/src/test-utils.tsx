import { vi } from "vitest";

/** 테스트 도우미: 주소별 응답을 정해 fetch를 바꾼다. 부른 주소는 `calls`에 남는다. */
export function mockFetch(routes: Record<string, { status?: number; body: unknown }>) {
  const calls: string[] = [];
  const fn = vi.fn(async (input: RequestInfo | URL) => {
    const url = typeof input === "string" ? input : input.toString();
    calls.push(url);
    const key = Object.keys(routes).find((k) => url === k || url.startsWith(`${k}?`));
    if (!key) return new Response("null", { status: 404 });
    const r = routes[key];
    return new Response(JSON.stringify(r.body), { status: r.status ?? 200 });
  });
  vi.stubGlobal("fetch", fn);
  return calls;
}

/** 로그인 상태 응답 */
export const ANONYMOUS = { authenticated: false, githubId: null, login: null, role: null };
export const OWNER = { authenticated: true, githubId: "1", login: "sunmoon", role: "ADMIN" };
