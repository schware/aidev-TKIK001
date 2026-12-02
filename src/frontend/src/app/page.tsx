import Link from "next/link";
import { ApiStatus } from "./api-status";
import { AuthStatus } from "./auth-status";

/**
 * 첫 화면. API 연결 상태와 로그인 상태를 보여 주고 내 문서로 간다(ARC-08).
 */
export default function Home() {
  return (
    <main>
      <h1>AI Thinking Archive</h1>
      <ApiStatus />
      <AuthStatus />
      <p>
        <Link href="/documents">내 문서</Link> · <Link href="/p">공개 문서</Link> · <Link href="/admin">관리</Link>
      </p>
    </main>
  );
}
