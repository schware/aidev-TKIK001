import { describe, expect, it } from "vitest";
import {
  addTag,
  defaultTypeCode,
  extractSqlBlocks,
  MAX_TAGS,
  selectableTypes,
  tagLimitMessage,
  templateOf,
  typeName,
} from "./documents";
import type { DocumentTypeDef } from "./api";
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

});

describe("문서 유형 공통코드 (TKIK001-D033)", () => {
  const types: DocumentTypeDef[] = [
    { code: "thought", displayName: "생각", bodyTemplate: "", sortOrder: 10, useYn: "N" },
    { code: "design", displayName: "설계", bodyTemplate: "# 설계", sortOrder: 20, useYn: "Y" },
    { code: "retro", displayName: "회고", bodyTemplate: "", sortOrder: 30, useYn: "Y" },
  ];

  it("표시 이름과 본문 틀은 목록에서 찾고, 없으면 코드·빈 틀", () => {
    expect(typeName(types, "design")).toBe("설계");
    expect(typeName(types, "nothing")).toBe("nothing");
    expect(typeName(null, "design")).toBe("design");
    expect(templateOf(types, "design")).toBe("# 설계");
    expect(templateOf(types, "nothing")).toBe("");
  });

  it("사용 중지 유형은 고를 수 없지만, 고치는 문서의 지금 유형이면 남긴다 (R-4)", () => {
    expect(selectableTypes(types).map((t) => t.code)).toEqual(["design", "retro"]);
    expect(selectableTypes(types, "thought").map((t) => t.code)).toEqual(["thought", "design", "retro"]);
  });

  it("새 문서 기본 유형은 사용 중 유형 중 가장 앞 (R-3)", () => {
    expect(defaultTypeCode(types)).toBe("design");
    expect(defaultTypeCode([])).toBe("");
  });
});

describe("검색창 안내 (TKIK001-D025)", () => {
  it("모든 단어가 1글자면 안내, 2글자 단어가 하나라도 있으면 통과", async () => {
    const { searchWarning } = await import("./search");
    expect(searchWarning("뷰")).toContain("2글자");
    expect(searchWarning("a * 뷰")).toContain("2글자");
    expect(searchWarning("뷰 튜닝")).toBeNull();
    expect(searchWarning("ORDER_ITEM")).toBeNull();
    expect(searchWarning("  ")).toBeNull();
  });
});

describe("저장 실패 안내 (TKIK001-D026)", () => {
  it("index_dirty·reconcile_required를 구분해 안내한다", async () => {
    const { apiErrorMessage } = await import("./documents");
    const { ApiError } = await import("./api");
    expect(apiErrorMessage(new ApiError(500, "index_dirty", "HTTP 500"))).toContain("목록·검색에 아직 반영되지");
    expect(apiErrorMessage(new ApiError(500, "reconcile_required", "HTTP 500"))).toContain("RECONCILE_REQUIRED");
    expect(apiErrorMessage(new ApiError(400, "invalid_input", "title is required"))).toBe("title is required");
  });
});
