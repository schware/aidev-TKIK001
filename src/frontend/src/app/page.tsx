import { ApiStatus } from "./api-status";
import { AuthStatus } from "./auth-status";

/**
 * 첫 화면. API 연결 상태와 로그인 상태를 보여 준다(ARC-08).
 */
export default function Home() {
  return (
    <main style={{ padding: "2rem", fontFamily: "system-ui, sans-serif" }}>
      <h1>AI Thinking Archive</h1>
      <ApiStatus />
      <AuthStatus />
    </main>
  );
}
