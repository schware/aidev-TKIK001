import { cleanup, render, screen } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { resetSessionForTest } from "@/lib/session";
import { ANONYMOUS, mockFetch, OWNER } from "@/test-utils";
import { LoginCard } from "./LoginCard";

let search = "";
vi.mock("next/navigation", () => ({ useSearchParams: () => new URLSearchParams(search) }));
vi.mock("next/link", () => ({
  default: ({ href, children, ...rest }: { href: string; children: React.ReactNode }) => (
    <a href={href} {...rest}>
      {children}
    </a>
  ),
}));

beforeEach(resetSessionForTest);
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  search = "";
});

/** #30 로그인 화면: 로그인은 GitHub OAuth 경로로 페이지 이동(D013), 거부되면 안내 */
describe("로그인 화면", () => {
  it("비로그인: GitHub 로그인 버튼은 OAuth 경로로 간다", async () => {
    mockFetch({ "/api/auth/me": { body: ANONYMOUS } });
    render(<LoginCard />);
    const button = await screen.findByText("GitHub로 소유자 로그인");
    expect(button.closest("a")?.getAttribute("href")).toBe("/api/auth/oauth2/authorization/github");
    expect(screen.queryByRole("alert")).toBeNull();
  });

  it("?login=denied면 거부 안내", async () => {
    search = "login=denied";
    mockFetch({ "/api/auth/me": { body: ANONYMOUS } });
    render(<LoginCard />);
    expect((await screen.findByRole("alert")).textContent).toContain("로그인이 거부되었습니다");
  });

  it("이미 로그인했으면 내 문서로 가는 링크", async () => {
    mockFetch({ "/api/auth/me": { body: OWNER } });
    render(<LoginCard />);
    expect((await screen.findByText(/로그인됨/)).closest("a")?.getAttribute("href")).toBe("/documents");
  });
});
