import { act, cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { SessionNotice } from "@/components/SessionNotice";
import { SiteHeader } from "@/components/SiteHeader";
import { ANONYMOUS, mockFetch, OWNER } from "@/test-utils";
import { listDocuments, updateDocument } from "./api";
import { clearDraft, draftKey, parseDraft, saveDraft } from "./draft";
import { rememberReturnPath, RETURN_TTL_MS, safeReturnPath, takeReturnPath } from "./login";
import { resetSessionForTest } from "./session";

const replace = vi.fn();
let pathname = "/";
vi.mock("next/navigation", () => ({
  usePathname: () => pathname,
  useRouter: () => ({ replace, push: vi.fn() }),
}));
vi.mock("next/link", () => ({
  default: ({ href, children, ...rest }: { href: string; children: React.ReactNode }) => (
    <a href={href} {...rest}>
      {children}
    </a>
  ),
}));

const ORIGIN = window.location.origin;

beforeEach(() => {
  resetSessionForTest();
  sessionStorage.clear();
  replace.mockReset();
  pathname = "/";
});
afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

/** 로그인 뒤 돌아갈 경로 (#38, SEC-04): 같은 사이트의 화면 경로만 */
describe("safeReturnPath", () => {
  it("사이트 안의 화면 경로는 받는다", () => {
    expect(safeReturnPath("/documents/abc/edit", ORIGIN)).toBe("/documents/abc/edit");
    expect(safeReturnPath("/documents?tag=a#x", ORIGIN)).toBe("/documents?tag=a#x");
  });

  it("바깥 주소·이상한 값은 거부한다", () => {
    for (const bad of [
      "//evil.example",
      "/\\evil.example",
      "http://evil.example/",
      "https://evil.example",
      "javascript:alert(1)",
      "evil.example",
      "/\t/evil.example",
      "/\n/evil.example",
      "/api/auth/logout",
      "/login",
      "",
      null,
      42,
    ]) {
      expect(safeReturnPath(bad, ORIGIN)).toBeNull();
    }
  });

  it("적어 둔 경로는 한 번만 꺼내고, 오래됐으면 버린다", () => {
    rememberReturnPath("/documents/new");
    expect(takeReturnPath()).toBe("/documents/new");
    expect(takeReturnPath()).toBeNull();

    rememberReturnPath("/documents/new");
    expect(takeReturnPath(Date.now() + RETURN_TTL_MS + 1)).toBeNull();

    sessionStorage.setItem("tkik001.returnTo", JSON.stringify({ path: "//evil.example", at: Date.now() }));
    expect(takeReturnPath()).toBeNull();
  });

  it("홈은 적지 않는다", () => {
    rememberReturnPath("/");
    expect(sessionStorage.getItem("tkik001.returnTo")).toBeNull();
  });
});

/** 저장하지 못한 입력 보관 (#38, sessionStorage) */
describe("draft", () => {
  it("보관·읽기·지우기", () => {
    expect(saveDraft("u1", { title: "t", type: "thought", summary: "", tags: ["a"], body: "b" })).toBe(true);
    const d = parseDraft(sessionStorage.getItem(draftKey("u1")));
    expect(d?.title).toBe("t");
    expect(d?.tags).toEqual(["a"]);
    clearDraft("u1");
    expect(sessionStorage.getItem(draftKey("u1"))).toBeNull();
    expect(draftKey(null)).toBe("tkik001.draft.new");
  });

  it("모양이 다른 값은 버린다", () => {
    expect(parseDraft("not json")).toBeNull();
    expect(parseDraft(JSON.stringify({ title: 1 }))).toBeNull();
    expect(parseDraft(null)).toBeNull();
  });
});

/** 401 공통 처리 (#38) */
describe("로그인이 끝났을 때", () => {
  it("소유자였으면 머리글이 로그아웃 상태로 바뀌고 공통 안내가 나온다", async () => {
    mockFetch({ "/api/auth/me": { body: OWNER }, "/api/documents": { status: 401, body: null } });
    const info = vi.spyOn(console, "info").mockImplementation(() => {});
    render(
      <>
        <SiteHeader />
        <SessionNotice />
      </>,
    );
    await screen.findByText("새 문서 작성");
    await act(async () => {
      await expect(listDocuments({ q: "비밀검색어" })).rejects.toMatchObject({ status: 401 });
    });
    expect(await screen.findByText(/로그인이 끝났습니다/)).toBeTruthy();
    expect(screen.getByText("다시 로그인")).toBeTruthy();
    expect(screen.queryByText("새 문서 작성")).toBeNull();
    expect(screen.queryByText(/HTTP 401/)).toBeNull();
    // log는 경로만. 검색어는 남기지 않는다 (TKIK001-D035)
    expect(info).toHaveBeenCalledWith("[session] expired path=/api/documents");
    expect(JSON.stringify(info.mock.calls)).not.toContain("비밀검색어");
    info.mockRestore();
  });

  it("처음부터 로그인하지 않은 방문자에게는 '끝났습니다'를 보이지 않는다", async () => {
    mockFetch({ "/api/auth/me": { body: ANONYMOUS }, "/api/documents": { status: 401, body: null } });
    render(<SessionNotice />);
    await act(async () => {
      await listDocuments().catch(() => {});
    });
    expect(screen.queryByText(/로그인이 끝났습니다/)).toBeNull();
  });

  it("다시 로그인한 뒤 적어 둔 화면으로 돌아간다", async () => {
    rememberReturnPath("/documents/u1/edit");
    mockFetch({ "/api/auth/me": { body: OWNER } });
    render(<SessionNotice />);
    await waitFor(() => expect(replace).toHaveBeenCalledWith("/documents/u1/edit"));
    expect(sessionStorage.getItem("tkik001.returnTo")).toBeNull();
  });

  it("[다시 로그인]은 지금 화면을 적어 두고 GitHub 로그인으로 간다", async () => {
    mockFetch({ "/api/auth/me": { body: OWNER }, "/api/documents": { status: 401, body: null } });
    vi.spyOn(console, "info").mockImplementation(() => {});
    const assign = vi.fn();
    const original = window.location;
    vi.stubGlobal("location", { ...original, assign, pathname: "/documents/u1/edit", search: "", origin: ORIGIN });
    render(<SessionNotice />);
    await waitFor(() => expect(fetch).toHaveBeenCalled());
    await new Promise((r) => setTimeout(r, 0));
    await act(async () => {
      await listDocuments().catch(() => {});
    });
    fireEvent.click(await screen.findByText("다시 로그인"));
    expect(assign).toHaveBeenCalledWith("/api/auth/oauth2/authorization/github");
    expect(JSON.parse(sessionStorage.getItem("tkik001.returnTo") ?? "{}").path).toBe("/documents/u1/edit");
  });
});

/** 다시 로그인한 뒤 옛 CSRF 토큰이면 한 번 새로 받아 다시 보낸다 (#38) */
describe("CSRF 다시 받기", () => {
  it("403이면 토큰을 새로 받고 한 번만 다시 보낸다", async () => {
    let puts = 0;
    const fn = vi.fn(async (input: RequestInfo | URL) => {
      const url = typeof input === "string" ? input : input.toString();
      if (url === "/api/auth/me") return new Response(JSON.stringify(OWNER), { status: 200 });
      puts++;
      return puts === 1
        ? new Response("null", { status: 403 })
        : new Response(JSON.stringify({ uuid: "u1" }), { status: 200 });
    });
    vi.stubGlobal("fetch", fn);
    const doc = await updateDocument("u1", { title: "t", type: "thought", summary: "", tags: [], body: "", version: 1 });
    expect(doc).toMatchObject({ uuid: "u1" });
    expect(puts).toBe(2);
  });
});
