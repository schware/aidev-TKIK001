import { useSyncExternalStore } from "react";
import { readCsrfToken } from "./api";
import { onUnauthorized } from "./auth-events";

/** `GET /api/auth/me` 응답 (Spring Boot `AuthController.Me`) */
export type Me = {
  authenticated: boolean;
  githubId: string | null;
  login: string | null;
  role: string | null;
};

/** 로그인 상태 */
export type Session = { kind: "loading" } | { kind: "ready"; me: Me } | { kind: "error"; message: string };

export { LOGIN_PATH } from "./login";

const ANONYMOUS: Me = { authenticated: false, githubId: null, login: null, role: null };
const LOADING: Session = { kind: "loading" };

let current: Session = LOADING;
let started = false;
const listeners = new Set<() => void>();

// 로그인했던 세션이 끝났는가 (#38). 머리글 아래 안내(SessionNotice)와 LoginRequired가 쓴다.
let expired = false;

function set(next: Session) {
  current = next;
  if (next.kind === "ready" && next.me.authenticated) expired = false;
  listeners.forEach((l) => l());
}

/*
 * API가 401을 주면: 로그인했던 상태였을 때만 "로그인이 끝남"으로 바꾼다. 처음부터 로그인하지 않은 방문자는 그대로 둔다.
 * log는 경로만 남긴다. 쓰던 내용·쿼리 문자열은 남기지 않는다(TKIK001-D035).
 */
onUnauthorized((path) => {
  if (current.kind !== "ready" || !current.me.authenticated) return;
  console.info(`[session] expired path=${path}`);
  expired = true;
  set({ kind: "ready", me: ANONYMOUS });
});

/**
 * 로그인 상태를 서버에서 다시 읽는다. 머리글·홈 등 여러 화면이 결과 하나를 같이 쓴다.
 * 실패하면 브라우저 콘솔(`[session]`)에 남긴다.
 */
export function refreshSession(): void {
  started = true;
  fetch("/api/auth/me", { cache: "no-store" })
    .then(async (res) => {
      // 401: 계정이 ACTIVE가 아니어서 세션이 끊긴 경우(AUTH-04)
      if (res.status === 401) return ANONYMOUS;
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return (await res.json()) as Me;
    })
    .then((me) => set({ kind: "ready", me }))
    .catch((err: unknown) => {
      const message = err instanceof Error ? err.message : String(err);
      console.error("[session] me failed:", message);
      set({ kind: "error", message });
    });
}

function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  if (!started) refreshSession();
  return () => listeners.delete(listener);
}

/**
 * 지금 로그인 상태. 처음 쓰는 화면이 `/api/auth/me`를 한 번 부르고, 다른 화면은 같은 결과를 쓴다.
 * 서버에서 그릴 때는 항상 "확인 중"이다(로그인 쿠키를 보지 않는다).
 *
 * @returns 로그인 상태
 */
export function useSession(): Session {
  return useSyncExternalStore(
    subscribe,
    () => current,
    () => LOADING,
  );
}

/**
 * 로그아웃한다. `X-XSRF-TOKEN` 헤더가 없으면 서버가 403으로 거부한다(SEC-03).
 *
 * @throws Error 서버가 거부했을 때
 */
export async function logout(): Promise<void> {
  const token = readCsrfToken();
  const res = await fetch("/api/auth/logout", {
    method: "POST",
    headers: token ? { "X-XSRF-TOKEN": token } : {},
  });
  if (!res.ok) {
    console.error("[session] logout failed: HTTP", res.status);
    throw new Error(`로그아웃 실패 (HTTP ${res.status})`);
  }
  refreshSession();
}

/**
 * 로그인했던 세션이 끝났는지 (#38). 서버에서 그릴 때는 항상 false.
 *
 * @returns 끝났으면 true. 다시 로그인하면 false로 돌아온다
 */
export function useSessionExpired(): boolean {
  return useSyncExternalStore(
    subscribe,
    () => expired,
    () => false,
  );
}

/** 테스트 전용: 상태를 처음으로 되돌린다. */
export function resetSessionForTest(): void {
  current = LOADING;
  started = false;
  expired = false;
  listeners.clear();
}
