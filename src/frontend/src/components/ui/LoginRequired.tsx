"use client";

import { startLogin } from "@/lib/login";
import { useSessionExpired } from "@/lib/session";
import { Box, btn, EmptyState } from "./parts";

/**
 * 로그인이 필요한 화면에서 로그인하지 않았을 때 보인다.
 * 로그인했다가 끝난 경우(#38)는 "로그인이 끝났습니다"로 알린다. [로그인]은 지금 화면을 적어 두고 GitHub 로그인으로 가서,
 * 로그인 뒤 이 화면으로 돌아온다.
 */
export function LoginRequired() {
  const expired = useSessionExpired();
  return (
    <Box>
      <EmptyState icon="lock" title={expired ? "로그인이 끝났습니다" : "로그인이 필요합니다"}>
        <p>
          {expired ? "다시 로그인하면 이 화면으로 돌아옵니다. " : "이 화면은 소유자만 볼 수 있습니다. "}
          <button type="button" className={`${btn.primary} ${btn.small}`} onClick={startLogin}>
            {expired ? "다시 로그인" : "로그인"}
          </button>
        </p>
      </EmptyState>
    </Box>
  );
}
