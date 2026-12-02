import { describe, expect, it } from "vitest";
import { addTag, BODY_TEMPLATES, extractSqlBlocks, MAX_TAGS, tagLimitMessage } from "./documents";
import { idFromKey, needsRedirect } from "./public-key";

describe("공개 주소 key 해석 (TKIK001-D016)", () => {
  it("slug 뒤의 8자리 id를 꺼낸다", () => {
    expect(idFromKey("ai-thinking-notes-3f2a9c1b")).toBe("3f2a9c1b");
    expect(idFromKey("3f2a9c1b")).toBe("3f2a9c1b");
  });

  it("전체 UUID id를 꺼낸다", () => {
    const uuid = "3f2a9c1b-0000-4000-8000-000000000001";
    expect(idFromKey(`query-tuning-${uuid}`)).toBe(uuid);
    expect(idFromKey(uuid)).toBe(uuid);
  });

  it("모양이 다르면 null", () => {
    expect(idFromKey("no-id-here")).toBeNull();
    expect(idFromKey("ABCDEF12")).toBeNull();
    expect(idFromKey("x3f2a9c1b")).toBeNull();
    expect(idFromKey("../3f2a9c1b/../etc")).toBeNull();
  });

  it("정식 주소와 다르면 301 대상", () => {
    expect(needsRedirect("/p/old-3f2a9c1b", "/p/new-3f2a9c1b")).toBe(true);
    expect(needsRedirect("/p/new-3f2a9c1b", "/p/new-3f2a9c1b")).toBe(false);
  });
});

describe("Tag 안내 (TKIK001-D017 답 1)", () => {
  it("6개까지는 안내 없음, 7개부터 지우라고 안내", () => {
    const six = ["a", "b", "c", "d", "e", "f"];
    expect(MAX_TAGS).toBe(6);
    expect(tagLimitMessage(six)).toBeNull();
    expect(tagLimitMessage([...six, "g"])).toContain("1개를 지워");
  });

  it("대소문자만 다른 Tag는 더하지 않는다", () => {
    expect(addTag(["ORDER_ITEM"], " order_item ")).toEqual(["ORDER_ITEM"]);
    expect(addTag(["ORDER_ITEM"], "dbo.Orders")).toEqual(["ORDER_ITEM", "dbo.Orders"]);
    expect(addTag([], "  ")).toEqual([]);
  });
});

describe("쿼리 문서 (TKIK001-D017)", () => {
  it("본문의 sql 블록만 모은다", () => {
    const body = "# Summary\n\n```sql\nSELECT * FROM A\n```\n\n```js\nx\n```\n\n```SQL\nUPDATE B SET x=1\n```\n";
    expect(extractSqlBlocks(body)).toBe("SELECT * FROM A;\nUPDATE B SET x=1");
    expect(extractSqlBlocks("no code")).toBe("");
  });

  it("query 틀은 Summary와 Query, sql 블록을 가진다", () => {
    expect(BODY_TEMPLATES.query).toContain("# Summary");
    expect(BODY_TEMPLATES.query).toContain("# Query");
    expect(BODY_TEMPLATES.query).toContain("```sql");
  });
});
