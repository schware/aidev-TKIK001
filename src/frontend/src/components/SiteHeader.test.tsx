import { cleanup, render, screen } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { resetSessionForTest } from "@/lib/session";
import { ANONYMOUS, mockFetch, OWNER } from "@/test-utils";
import { SiteHeader } from "./SiteHeader";

vi.mock("next/navigation", () => ({
  usePathname: () => "/p",
  useSearchParams: () => new URLSearchParams(""),
}));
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
});

/** #25 공통 머리글: 로그인 여부에 따라 메뉴가 다르다. 권한 판단은 서버가 하고, 이것은 화면 편의다. */
describe("머리글", () => {
  it("비로그인: 공개 아카이브와 로그인 버튼만", async () => {
    mockFetch({ "/api/auth/me": { body: ANONYMOUS } });
    render(<SiteHeader />);
    expect(await screen.findByText("GitHub로 로그인")).toBeTruthy();
    expect(screen.getByText("공개 아카이브")).toBeTruthy();
    expect(screen.queryByText("내 문서")).toBeNull();
    expect(screen.queryByText("관리 상태")).toBeNull();
    expect(screen.queryByText("새 문서 작성")).toBeNull();
  });

  it("소유자: 내 문서·관리 상태·새 문서 작성, 로그인명", async () => {
    mockFetch({ "/api/auth/me": { body: OWNER } });
    render(<SiteHeader />);
    expect(await screen.findByText("새 문서 작성")).toBeTruthy();
    expect(screen.getByText("내 문서")).toBeTruthy();
    expect(screen.getByText("관리 상태")).toBeTruthy();
    expect(screen.getAllByText("sunmoon").length).toBeGreaterThan(0);
    expect(screen.queryByText("GitHub로 로그인")).toBeNull();
  });

  it("지금 화면의 메뉴는 aria-current", async () => {
    mockFetch({ "/api/auth/me": { body: ANONYMOUS } });
    render(<SiteHeader />);
    await screen.findByText("GitHub로 로그인");
    expect(screen.getByText("공개 아카이브").closest("a")?.getAttribute("aria-current")).toBe("page");
  });
});
