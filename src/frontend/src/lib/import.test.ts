import { describe, expect, it } from "vitest";
import { decodeText, IMPORT_MAX_BYTES, ImportError, importFile, stripFrontMatter, titleFromBody, wrapSql } from "./import";

const utf8 = (s: string) => new TextEncoder().encode(s);
// "한글" in CP949(EUC-KR)
const CP949_HANGUL = [0xc7, 0xd1, 0xb1, 0xdb];

/** #31 md 파일 불러오기: 파일은 서버로 가지 않고, 브라우저가 읽어 폼에 넣는다. */
describe("파일 불러오기", () => {
  it("UTF-8은 그대로, BOM과 CRLF는 정리", () => {
    expect(decodeText(utf8("﻿# 제목\r\n본문\r\n"))).toEqual({ text: "# 제목\n본문\n", cp949: false });
  });

  it("UTF-8이 아니면 CP949로 읽는다 (sql.md가 CP949 + CRLF)", () => {
    const bytes = new Uint8Array([...CP949_HANGUL, 0x0d, 0x0a]);
    expect(decodeText(bytes)).toEqual({ text: "한글\n", cp949: true });
  });

  it("맨 위 Front Matter는 뗀다", () => {
    expect(stripFrontMatter("---\ntitle: x\nid: y\n---\n\n# 본문\n")).toEqual({ body: "# 본문\n", removed: true });
    expect(stripFrontMatter("# 본문\n---\n")).toEqual({ body: "# 본문\n---\n", removed: false });
  });

  it("첫 줄 # 제목을 찾는다", () => {
    expect(titleFromBody("\n# AI 정리 결과 #\n본문")).toBe("AI 정리 결과");
    expect(titleFromBody("## 소제목\n")).toBeNull();
    expect(titleFromBody("본문만")).toBeNull();
  });

  it("sql은 쿼리 틀에 넣는다", () => {
    expect(wrapSql("SELECT 1 FROM DUAL;\n\n")).toBe("# Summary\n\n\n\n# Query\n\n```sql\nSELECT 1 FROM DUAL;\n```\n");
    // 관리 화면에서 틀을 바꿔도 쿼리는 사라지지 않는다 (TKIK001-D033 검토 R-2)
    expect(wrapSql("SELECT 1", "# 메모\n\n```sql\n\n```\n")).toBe("# 메모\n\n```sql\nSELECT 1\n```\n");
    expect(wrapSql("SELECT 1", "# 메모만\n")).toBe("# 메모만\n\n```sql\nSELECT 1\n```\n");
    expect(wrapSql("SELECT 1", "")).toBe("```sql\nSELECT 1\n```\n");
    expect(wrapSql("SELECT '$&'", "```sql\n\n```")).toBe("```sql\nSELECT '$&'\n```");
    const r = importFile("tune.SQL", utf8("SELECT * FROM ORDER_ITEM"));
    expect(r.kind).toBe("sql");
    expect(r.body).toContain("```sql\nSELECT * FROM ORDER_ITEM\n```");
  });

  it("md·txt는 본문, 제목과 Front Matter 정보", () => {
    const r = importFile("result.md", utf8("---\na: 1\n---\n# 결과\n내용"));
    expect(r).toMatchObject({ kind: "text", body: "# 결과\n내용", title: "결과", frontMatterRemoved: true });
    expect(importFile("note.txt", utf8("메모")).body).toBe("메모");
  });

  it("다른 확장자와 1 MiB 초과는 거부", () => {
    expect(() => importFile("a.html", utf8("<b>x</b>"))).toThrow(ImportError);
    expect(() => importFile("big.md", new Uint8Array(IMPORT_MAX_BYTES + 1))).toThrow(/1 MiB/);
  });
});
