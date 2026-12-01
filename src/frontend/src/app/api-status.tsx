"use client";

import { useEffect, useState } from "react";

/** `GET /api/system/ping` 응답 (Spring Boot `SystemController.PingResponse`) */
type Ping = {
  status: string;
  service: string;
  version: string;
  schemaVersion: string;
  time: string;
};

type State =
  | { kind: "loading" }
  | { kind: "ok"; ping: Ping }
  | { kind: "error"; message: string };

/**
 * 브라우저에서 같은 주소의 `/api/system/ping`을 불러 결과를 보여 준다.
 * Next.js가 이 요청을 Spring Boot로 넘기므로, 성공하면 두 서버의 연결이 확인된 것이다.
 * 실패하면 HTTP 상태나 오류 메시지를 화면과 브라우저 콘솔에 남긴다.
 */
export function ApiStatus() {
  const [state, setState] = useState<State>({ kind: "loading" });

  useEffect(() => {
    let cancelled = false;
    fetch("/api/system/ping", { cache: "no-store" })
      .then(async (res) => {
        if (!res.ok) {
          throw new Error(`HTTP ${res.status}`);
        }
        return (await res.json()) as Ping;
      })
      .then((ping) => {
        if (!cancelled) setState({ kind: "ok", ping });
      })
      .catch((err: unknown) => {
        const message = err instanceof Error ? err.message : String(err);
        console.error("[api-status] ping failed:", message);
        if (!cancelled) setState({ kind: "error", message });
      });
    return () => {
      cancelled = true;
    };
  }, []);

  if (state.kind === "loading") {
    return <p>API 연결 확인 중…</p>;
  }
  if (state.kind === "error") {
    return <p role="alert">API 연결 실패: {state.message}</p>;
  }
  const { ping } = state;
  return (
    <p>
      API 연결됨 — {ping.service} {ping.version}, DB 스키마 v{ping.schemaVersion}
    </p>
  );
}
