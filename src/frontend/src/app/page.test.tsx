import { cleanup, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { INTRO } from "@/lib/home";
import { resetSessionForTest } from "@/lib/session";
import { ANONYMOUS, mockFetch, OWNER } from "@/test-utils";
import Home from "./page";

const replace = vi.fn();
let search = "";
vi.mock("next/navigation", () => ({
  useRouter: () => ({ replace }),
  useSearchParams: () => new URLSearchParams(search),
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
  replace.mockReset();
  search = "";
});

const publicDoc = {
  id: "12345678",
  path: "/p/hello-12345678",
  title: "공개 글",
  type: "thought",
  summary: null,
  tags: ["회고"],
  createdAt: "2026-12-01T00:00:00Z",
  updatedAt: "2026-12-01T00:00:00Z",
};

/** #25 홈: 로그인 여부에 따라 다르다. 비로그인은 공개 API만 부른다(TKIK001-D024). */
describe("홈", () => {
  it("비로그인: 소개와 공개 문서, 소유자 API는 부르지 않는다", async () => {
    const calls = mockFetch({
      "/api/auth/me": { body: ANONYMOUS },
      "/api/public/documents": { body: [publicDoc] },
      "/api/public/tags": { body: [{ tag: "회고", count: 1 }] },
    });
    render(<Home />);
    expect(await screen.findByText("공개 글")).toBeTruthy();
    expect(screen.getByText(INTRO)).toBeTruthy();
    expect(calls.some((u) => u.startsWith("/api/documents") || u.startsWith("/api/admin"))).toBe(false);
  });

  it("로그인이 거부되어 /?login=denied로 오면 /login의 거부 안내로 넘긴다 (#30)", async () => {
    search = "login=denied";
    mockFetch({
      "/api/auth/me": { body: ANONYMOUS },
      "/api/public/documents": { body: [] },
      "/api/public/tags": { body: [] },
    });
    render(<Home />);
    await waitFor(() => expect(replace).toHaveBeenCalledWith("/login?login=denied"));
  });

  it("비로그인: 공개 문서가 없으면 안내", async () => {
    mockFetch({
      "/api/auth/me": { body: ANONYMOUS },
      "/api/public/documents": { body: [] },
      "/api/public/tags": { body: [] },
    });
    render(<Home />);
    expect(await screen.findByText("아직 공개한 글이 없습니다")).toBeTruthy();
  });

  it("소유자: 내 최근 문서와 Git 경고", async () => {
    mockFetch({
      "/api/auth/me": { body: OWNER },
      "/api/documents": {
        body: [
          {
            uuid: "u1",
            scope: "private",
            title: "비공개 생각",
            type: "thought",
            summary: null,
            tags: [],
            version: 1,
            updatedAt: "2026-12-01T00:00:00Z",
          },
        ],
      },
      "/api/admin/status": {
        body: {
          version: "x",
          schemaVersion: "2",
          serverTime: "2026-12-01T00:00:00Z",
          indexedDocuments: 1,
          git: { available: true, uncommittedFiles: 2, lastCommitAt: null, lastFailure: null, lastFailureAt: null },
          lastReindex: null,
        },
      },
    });
    render(<Home />);
    expect(await screen.findByText("비공개 생각")).toBeTruthy();
    expect(screen.getByText("내 최근 문서")).toBeTruthy();
    expect(await screen.findByText(/아직 변경 이력\(Git\)에 남지 않은 것/)).toBeTruthy();
  });
});
