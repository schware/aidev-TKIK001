import { cleanup, render } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { DocumentList } from "./DocumentList";
import { Markdown, safeUrl } from "./Markdown";
import { TagChips } from "./ui/parts";

// next/link는 Next.js 라우터 밖(jsdom)에서 쓰지 않도록 보통 <a>로 바꾼다.
vi.mock("next/link", () => ({
  default: ({ href, children, ...rest }: { href: string; children: React.ReactNode }) => (
    <a href={href} {...rest}>
      {children}
    </a>
  ),
}));

/**
 * T-14: Markdown 렌더링 결과에서 `<script>`·이벤트 속성·`javascript:` URL이 제거되고,
 * 제목·Tag가 escape된다 (SEC-05, ARC-09, TKIK001-D021).
 *
 * 내 문서 화면, 공개 문서, 편집 미리보기가 모두 이 {@link Markdown} 하나를 쓰므로(D021 결론 3)
 * 이 컴포넌트를 검사하면 세 화면을 모두 검사한 것이다.
 */

afterEach(cleanup);

function html(source: string): string {
  return render(<Markdown source={source} />).container.innerHTML;
}

describe("T-14 Markdown 정제", () => {
  it("script 태그를 그리지 않는다", () => {
    const { container } = render(<Markdown source={"안녕\n\n<script>alert(1)</script>\n\n끝"} />);
    expect(container.querySelector("script")).toBeNull();
    expect(container.innerHTML).not.toContain("<script");
    expect(container.textContent).toContain("안녕");
  });

  it("생 HTML과 이벤트 속성을 그리지 않는다", () => {
    const out = html('<img src="x" onerror="alert(1)">\n\n<div onclick="alert(1)">x</div>\n\n<iframe src="https://evil.example"></iframe>');
    expect(out).not.toMatch(/onerror|onclick|<iframe|<img/i);
  });

  it("javascript:·data:·vbscript: 링크와 이미지를 버린다", () => {
    const { container } = render(
      <Markdown
        source={[
          "[a](javascript:alert(1))",
          "[b](JaVaScRiPt:alert(1))",
          "[c](data:text/html;base64,PHNjcmlwdD4=)",
          "[d](vbscript:msgbox)",
          "![e](javascript:alert(1))",
          "[f](//evil.example/x)",
        ].join("\n\n")}
      />,
    );
    for (const a of Array.from(container.querySelectorAll("a"))) {
      const href = a.getAttribute("href") ?? "";
      expect(href).not.toMatch(/^(javascript|data|vbscript):|^\/\//i);
    }
    for (const img of Array.from(container.querySelectorAll("img"))) {
      expect(img.getAttribute("src") ?? "").not.toMatch(/javascript:/i);
    }
  });

  it("안전한 링크는 남긴다", () => {
    const { container } = render(<Markdown source={"[x](https://example.com) [y](/p/a-3f2a9c1b) [z](mailto:a@b.c)"} />);
    const hrefs = Array.from(container.querySelectorAll("a")).map((a) => a.getAttribute("href"));
    expect(hrefs).toEqual(["https://example.com", "/p/a-3f2a9c1b", "mailto:a@b.c"]);
  });

  it("safeUrl 허용 목록", () => {
    expect(safeUrl("https://a.b")).toBe("https://a.b");
    expect(safeUrl("#top")).toBe("#top");
    expect(safeUrl("javascript:alert(1)")).toBe("");
    expect(safeUrl("data:image/png;base64,AA")).toBe("");
    expect(safeUrl("//evil.example")).toBe("");
    expect(safeUrl("ftp://a.b")).toBe("");
  });

  it("sql 코드 블록에 색상 클래스를 붙인다 (TKIK001-D017)", () => {
    const { container } = render(<Markdown source={"```sql\nSELECT * FROM ORDER_ITEM WHERE ID = 1\n```"} />);
    const code = container.querySelector("pre code");
    expect(code?.className).toContain("language-sql");
    expect(container.querySelector(".hljs-keyword")?.textContent).toMatch(/SELECT/i);
  });

  it("코드 블록 안의 <script>는 글자로만 보인다", () => {
    const { container } = render(<Markdown source={"```html\n<script>alert(1)</script>\n```"} />);
    expect(container.querySelector("script")).toBeNull();
    expect(container.textContent).toContain("<script>alert(1)</script>");
  });
});

describe("T-14 제목·Tag escape", () => {
  it("목록의 제목·Tag·요약 HTML을 글자 그대로 보여 준다", () => {
    const evil = '<img src=x onerror="alert(1)">';
    const { container } = render(
      <>
        <DocumentList
          items={[
            {
              key: "1",
              href: "/p/x-12345678",
              title: evil,
              type: "query",
              summary: "<script>x</script>",
              tags: [evil, "ORDER_ITEM"],
              updatedAt: "2026-12-02T00:00:00Z",
            },
          ]}
        />
        <TagChips tags={[evil]} />
      </>,
    );
    expect(container.querySelector("img")).toBeNull();
    expect(container.querySelector("script")).toBeNull();
    expect(container.textContent).toContain(evil);
  });
});
