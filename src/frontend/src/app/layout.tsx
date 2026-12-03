import type { Metadata } from "next";
import { Suspense } from "react";
import { SessionNotice } from "@/components/SessionNotice";
import { SiteHeader, SiteHeaderFallback } from "@/components/SiteHeader";
import "./globals.css";

export const metadata: Metadata = {
  title: { default: "AI Thinking Archive", template: "%s · AI Thinking Archive" },
  description: "한 사람의 생각이 어떻게 자라는지 기록하는 개인 아카이브",
};

/**
 * 모든 화면의 공통 틀: 머리글 막대 + 화면 본문 (#25).
 * 스타일은 공통 CSS 변수와 CSS Modules로만 만든다(TKIK001-D022).
 * 머리글은 지금 주소를 읽으므로 Suspense로 감싼다(Next.js cacheComponents, `usePathname`).
 * 머리글 아래에 로그인이 끝났을 때의 공통 안내가 붙는다(#38, `SessionNotice`).
 */
export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="ko">
      <body>
        <Suspense fallback={<SiteHeaderFallback />}>
          <SiteHeader />
        </Suspense>
        <Suspense fallback={null}>
          <SessionNotice />
        </Suspense>
        {children}
      </body>
    </html>
  );
}
