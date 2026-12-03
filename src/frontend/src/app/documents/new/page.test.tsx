import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ANONYMOUS, mockFetch } from "@/test-utils";
import NewDocumentPage from "./page";

const push = vi.fn();
vi.mock("next/navigation", () => ({ useRouter: () => ({ push }) }));
vi.mock("next/link", () => ({
  default: ({ href, children, ...rest }: { href: string; children: React.ReactNode }) => (
    <a href={href} {...rest}>
      {children}
    </a>
  ),
}));

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  push.mockReset();
});

/**
 * Next.js는 최근 화면을 입력값째 보존한다(cacheComponents). 새 문서를 저장한 뒤
 * 다시 "새 문서 작성"으로 오면 빈 폼이어야 한다(Sun&Moon 2026-12-03 확인한 문제).
 */
describe("새 문서", () => {
  it("저장에 성공하면 폼이 비워진다", async () => {
    mockFetch({
      "/api/auth/me": { body: ANONYMOUS },
      "/api/document-types": {
        body: [{ code: "thought", displayName: "생각", bodyTemplate: "", sortOrder: 10, useYn: "Y" }],
      },
      "/api/documents": {
        body: {
          uuid: "u1",
          scope: "private",
          title: "첫 문서",
          type: "thought",
          summary: null,
          tags: [],
          version: 1,
          updatedAt: "2026-12-03T00:00:00Z",
          createdAt: "2026-12-03T00:00:00Z",
          body: "",
          publicPath: null,
        },
      },
    });
    render(<NewDocumentPage />);
    // 유형 목록을 받아 기본 유형이 정해져야 저장할 수 있다(TKIK001-D033).
    await waitFor(() => expect((screen.getAllByRole("combobox")[0] as HTMLSelectElement).value).toBe("thought"));
    const title = () => screen.getByLabelText(/제목/) as HTMLInputElement;
    fireEvent.change(title(), { target: { value: "첫 문서" } });
    expect(title().value).toBe("첫 문서");
    fireEvent.click(screen.getByText("저장하기"));
    await waitFor(() => expect(push).toHaveBeenCalledWith("/documents/u1"));
    await waitFor(() => expect(title().value).toBe(""));
  });
});
