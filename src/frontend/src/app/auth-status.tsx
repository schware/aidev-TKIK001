"use client";

import { useEffect, useState } from "react";

/** `GET /api/auth/me` 응답 (Spring Boot `AuthController.Me`) */
type Me = {
  authenticated: boolean;
  githubId: string | null;
  login: string | null;
  role: string | null;
};

type State =
  | { kind: "loading" }
  | { kind: "ready"; me: Me; denied: boolean }
  | { kind: "error"; message: string };

/** GitHub 로그인 시작 경로 (TKIK001-D013). 페이지 이동으로 연다. */
const LOGIN_PATH = "/api/auth/oauth2/authorization/github";

/**
 * 브라우저 쿠키에서 CSRF 토큰(`XSRF-TOKEN`)을 읽는다.
 * Spring Boot가 `/api/auth/me` 응답에서 이 쿠키를 만든다(SEC-03).
 *
 * @returns 토큰. 쿠키가 없으면 null
 */
export function readCsrfToken(): string | null {
  const match = document.cookie.split("; ").find((c) => c.startsWith("XSRF-TOKEN="));
  return match ? decodeURIComponent(match.substring("XSRF-TOKEN=".length)) : null;
}

async function fetchMe(): Promise<Me> {
  const res = await fetch("/api/auth/me", { cache: "no-store" });
  if (res.status === 401) {
    // 계정이 ACTIVE가 아니어서 세션이 끊긴 경우(AUTH-04)
    return { authenticated: false, githubId: null, login: null, role: null };
  }
  if (!res.ok) {
    throw new Error(`HTTP ${res.status}`);
  }
  return (await res.json()) as Me;
}

/**
 * 로그인 상태를 보여 주고 로그인·로그아웃을 한다.
 *
 * - 로그인: Spring Boot의 GitHub 로그인 시작 경로로 페이지를 이동한다. 성공하면 `/`로, 거부되면 `/?login=denied`로 돌아온다.
 * - 로그아웃: `X-XSRF-TOKEN` 헤더를 붙여 `POST /api/auth/logout`을 부른다. 헤더가 없으면 서버가 403으로 거부한다.
 * 실패하면 화면과 브라우저 콘솔(`[auth-status]`)에 남긴다.
 */
export function AuthStatus() {
  const [state, setState] = useState<State>({ kind: "loading" });

  const load = () => {
    fetchMe()
      .then((me) => {
        // 로그인이 거부되면 Spring Boot가 /?login=denied 로 돌려보낸다.
        const denied = new URLSearchParams(window.location.search).get("login") === "denied";
        setState({ kind: "ready", me, denied });
      })
      .catch((err: unknown) => {
        const message = err instanceof Error ? err.message : String(err);
        console.error("[auth-status] me failed:", message);
        setState({ kind: "error", message });
      });
  };

  useEffect(() => {
    load();
  }, []);

  const logout = async () => {
    const token = readCsrfToken();
    const res = await fetch("/api/auth/logout", {
      method: "POST",
      headers: token ? { "X-XSRF-TOKEN": token } : {},
    });
    if (!res.ok) {
      console.error("[auth-status] logout failed: HTTP", res.status);
      setState({ kind: "error", message: `로그아웃 실패 (HTTP ${res.status})` });
      return;
    }
    load();
  };

  if (state.kind === "loading") {
    return <p>로그인 상태 확인 중…</p>;
  }
  if (state.kind === "error") {
    return <p role="alert">로그인 상태 확인 실패: {state.message}</p>;
  }
  const { me, denied } = state;
  if (!me.authenticated) {
    return (
      <div>
        {denied && <p role="alert">로그인이 거부되었습니다. 소유자 계정만 로그인할 수 있습니다.</p>}
        <a href={LOGIN_PATH}>GitHub로 로그인</a>
      </div>
    );
  }
  return (
    <div>
      <p>
        로그인됨 — {me.login ?? "(이름 없음)"} ({me.role})
      </p>
      <button type="button" onClick={logout}>
        로그아웃
      </button>
    </div>
  );
}
