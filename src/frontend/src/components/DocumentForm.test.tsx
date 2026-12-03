import { cleanup, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { DocumentTypeDef, DocumentView } from "@/lib/api";
import { DocumentForm } from "./DocumentForm";

/** 유형 목록 (TKIK001-D033). 테스트마다 바꿀 수 있게 변수로 둔다. */
const BASE_TYPES: DocumentTypeDef[] = [
  { code: "thought", displayName: "생각", bodyTemplate: "", sortOrder: 10, useYn: "Y" },
  { code: "design", displayName: "설계", bodyTemplate: "", sortOrder: 20, useYn: "Y" },
  { code: "decision", displayName: "결정", bodyTemplate: "", sortOrder: 30, useYn: "Y" },
  { code: "query", displayName: "쿼리", bodyTemplate: "# Summary\n\n\n\n# Query\n\n```sql\n\n```\n", sortOrder: 40, useYn: "Y" },
];
let types: DocumentTypeDef[] = BASE_TYPES;
vi.mock("@/lib/document-types", () => ({ useDocumentTypes: () => types }));

vi.mock("next/link", () => ({
  default: ({ href, children, ...rest }: { href: string; children: React.ReactNode }) => (
    <a href={href} {...rest}>
      {children}
    </a>
  ),
}));

afterEach(() => {
  cleanup();
  types = BASE_TYPES;
});

const file = (name: string, text: string) => new File([text], name);
const choose = (f: File) => fireEvent.change(screen.getByTestId("import-file"), { target: { files: [f] } });
const body = () => (screen.getByLabelText("본문") as HTMLTextAreaElement).value;
/** 열린 확인 창 (닫힌 확인 창도 DOM에는 있으므로 open인 것을 기다린다) */
const openDialog = () =>
  waitFor(() => {
    const d = document.querySelector("dialog[open]");
    if (!d) throw new Error("확인 창이 열리지 않음");
    return d as HTMLElement;
  });
const type = () => (screen.getAllByRole("combobox")[0] as HTMLSelectElement).value;

const existing: DocumentView = {
  uuid: "4a8e91c2-55aa-4def-9001-910b77889900",
  scope: "private",
  title: "기존 문서",
  type: "thought",
  summary: null,
  tags: [],
  version: 3,
  updatedAt: "2026-12-03T00:00:00Z",
  createdAt: "2026-12-03T00:00:00Z",
  body: "원래 본문",
  publicPath: null,
};

/** #31 [md 파일 불러오기] (Sun&Moon 2026-12-03: 새 문서·편집 둘 다, 편집은 유형을 바꾸지 않음) */
describe("작성 화면의 md 파일 불러오기", () => {
  it("새 문서: 본문과 비어 있는 제목을 채운다", async () => {
    render(<DocumentForm initial={null} cancelHref="/documents" onSaved={() => {}} />);
    choose(file("result.md", "# AI 정리\n내용"));
    await waitFor(() => expect(body()).toBe("# AI 정리\n내용"));
    expect((screen.getByLabelText(/제목/) as HTMLInputElement).value).toBe("AI 정리");
    expect(screen.getByText(/저장해야 문서가 됩니다/)).toBeTruthy();
  });

  it("새 문서: sql이면 유형이 query가 되고 쿼리 틀에 들어간다", async () => {
    render(<DocumentForm initial={null} cancelHref="/documents" onSaved={() => {}} />);
    choose(file("q.sql", "SELECT 1"));
    await waitFor(() => expect(body()).toContain("```sql\nSELECT 1\n```"));
    expect(type()).toBe("query");
  });

  it("편집: 본문을 바꾸기 전에 묻고, 유형은 그대로", async () => {
    render(<DocumentForm initial={existing} cancelHref="/documents/x" onSaved={() => {}} />);
    choose(file("q.sql", "SELECT 2"));
    expect(within(await openDialog()).getByText("본문을 파일 내용으로 바꿀까요?")).toBeTruthy();
    expect(body()).toBe("원래 본문");
    fireEvent.click(within(await openDialog()).getByText("파일 내용으로 바꾸기"));
    await waitFor(() => expect(body()).toContain("SELECT 2"));
    expect(type()).toBe("thought");
    expect((screen.getByLabelText(/제목/) as HTMLInputElement).value).toBe("기존 문서");
  });

  it("편집: 취소하면 본문이 그대로", async () => {
    render(<DocumentForm initial={existing} cancelHref="/documents/x" onSaved={() => {}} />);
    choose(file("a.md", "새 내용"));
    fireEvent.click(within(await openDialog()).getByText("취소"));
    expect(body()).toBe("원래 본문");
  });

  it("다른 확장자는 안내만", async () => {
    render(<DocumentForm initial={null} cancelHref="/documents" onSaved={() => {}} />);
    choose(file("a.html", "<b>x</b>"));
    expect(await screen.findByText(/파일만 불러올 수 있습니다/)).toBeTruthy();
    expect(body()).toBe("");
  });
});

/** 유형 공통코드 (TKIK001-D033 검토 R-2·R-3·R-4) */
describe("작성 화면의 유형", () => {
  const off = (code: string) => types.map((t) => (t.code === code ? { ...t, useYn: "N" as const } : t));
  const optionValues = () =>
    Array.from((screen.getAllByRole("combobox")[0] as HTMLSelectElement).options).map((o) => o.value);

  it("새 문서: 사용 중지 유형은 목록에 없고, 기본값은 사용 중 유형 중 가장 앞", async () => {
    types = off("thought");
    render(<DocumentForm initial={null} cancelHref="/documents" onSaved={() => {}} />);
    await waitFor(() => expect(type()).toBe("design"));
    expect(optionValues()).toEqual(["design", "decision", "query"]);
  });

  it("편집: 지금 유형이 사용 중지여도 그대로 남는다", () => {
    types = off("thought");
    render(<DocumentForm initial={existing} cancelHref="/documents/x" onSaved={() => {}} />);
    expect(type()).toBe("thought");
    expect(optionValues()).toEqual(["thought", "design", "decision", "query"]);
    expect(screen.getByText(/사용 중지/)).toBeTruthy();
  });

  it("새 문서: 유형을 고르면 관리 화면의 본문 틀이 들어간다", () => {
    types = types.map((t) => (t.code === "design" ? { ...t, bodyTemplate: "# 설계 틀\n" } : t));
    render(<DocumentForm initial={null} cancelHref="/documents" onSaved={() => {}} />);
    fireEvent.change(screen.getAllByRole("combobox")[0], { target: { value: "design" } });
    expect(body()).toBe("# 설계 틀\n");
  });

  it("새 문서: query가 사용 중지면 sql을 불러와도 유형은 그대로, 쿼리는 사라지지 않는다", async () => {
    types = off("query").map((t) => (t.code === "query" ? { ...t, bodyTemplate: "# 메모만\n" } : t));
    render(<DocumentForm initial={null} cancelHref="/documents" onSaved={() => {}} />);
    choose(file("q.sql", "SELECT 3"));
    await waitFor(() => expect(body()).toBe("# 메모만\n\n```sql\nSELECT 3\n```\n"));
    expect(type()).toBe("thought");
  });
});
