"use client";

import { usePathname, useRouter } from "next/navigation";
import { useEffect } from "react";
import { startLogin, takeReturnPath } from "@/lib/login";
import { useSession, useSessionExpired } from "@/lib/session";
import { btn, Flash } from "./ui/parts";
import styles from "./site-header.module.css";

/**
 * 로그인이 끝났을 때의 공통 안내와, 다시 로그인한 뒤 원래 화면으로 돌아가기 (#38).
 *
 * - API가 401을 주면(`lib/api.ts` → `lib/session.ts`) 머리글 아래에 "로그인이 끝났습니다 [다시 로그인]"을 보인다.
 *   "HTTP 401"을 그대로 보이지 않는다. 머리글은 로그아웃 상태로 바뀐다.
 * - [다시 로그인]은 지금 화면을 이 탭에 적어 두고 GitHub 로그인으로 간다. 서버는 고정 주소(`/`)로 돌려보내므로(D013),
 *   로그인이 확인되면 적어 둔 경로로 옮긴다. 같은 사이트 안의 경로만 받는다(`safeReturnPath`, SEC-04).
 * - 끝나기 전 알림과 세션을 늘리는 주기 요청은 하지 않는다(Sun&Moon 2026-12-03, D014).
 * 주소를 읽으므로 layout에서 Suspense로 감싼다.
 */
export function SessionNotice() {
  const session = useSession();
  const expired = useSessionExpired();
  const router = useRouter();
  const pathname = usePathname();
  const owner = session.kind === "ready" && session.me.authenticated;

  useEffect(() => {
    if (!owner) return;
    const back = takeReturnPath();
    if (back && back !== pathname) router.replace(back);
  }, [owner, pathname, router]);

  if (!expired) return null;
  return (
    <div className={styles.notice} role="alert">
      <Flash tone="warning">
        <p>
          로그인이 끝났습니다(일정 시간 요청이 없었거나 서버가 다시 시작됨). 다시 로그인하면 이 화면으로 돌아옵니다. 저장하지 못한
          내용은 이 탭에 보관됩니다.{" "}
          <button type="button" className={`${btn.primary} ${btn.small}`} onClick={startLogin}>
            다시 로그인
          </button>
        </p>
      </Flash>
    </div>
  );
}
