import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "AI Thinking Archive",
  description: "생각이 발전하는 과정을 모아 두는 개인 아카이브",
};

/**
 * 모든 화면의 공통 틀. UI 라이브러리는 아직 정하지 않았다(TKIK001-D007 미해결 질문 2).
 */
export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="ko">
      <body>{children}</body>
    </html>
  );
}
