import type { Metadata } from "next";
import { Suspense } from "react";
import { LoginCard } from "./LoginCard";
import styles from "./login.module.css";

export const metadata: Metadata = { title: "소유자 로그인" };

/**
 * 소유자 로그인 화면 `/login` (#30, 시안 docs/design/stitch_tkik001/github_oauth_api_auth).
 * 로그인 동작은 그대로 GitHub OAuth 경로로 페이지 이동이다(TKIK001-D013). 거부 안내는 `?login=denied`로 보인다.
 */
export default function LoginPage() {
  return (
    <main className={styles.page}>
      <Suspense fallback={null}>
        <LoginCard />
      </Suspense>
    </main>
  );
}
