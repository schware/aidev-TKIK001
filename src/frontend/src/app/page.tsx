import { ApiStatus } from "./api-status";

/**
 * 첫 화면. D1에서는 브라우저 → Next.js → Spring Boot 연결만 보여 준다(ARC-08, T-35 기본).
 */
export default function Home() {
  return (
    <main style={{ padding: "2rem", fontFamily: "system-ui, sans-serif" }}>
      <h1>AI Thinking Archive</h1>
      <ApiStatus />
    </main>
  );
}
