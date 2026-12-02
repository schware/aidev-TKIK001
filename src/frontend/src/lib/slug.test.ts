import { describe, expect, it } from "vitest";
import { expectedPublicPath, slugOf } from "./slug";

/** 서버 PublicDocumentKeysTest와 같은 사례 (TKIK001-D016). 규칙이 어긋나면 미리보기가 실제 주소와 달라진다. */
describe("공개 주소 미리보기", () => {
  it("영문 소문자·숫자만 남기고 나머지는 하이픈 하나", () => {
    expect(slugOf("AI Thinking Notes v2")).toBe("ai-thinking-notes-v2");
    expect(slugOf("AI 생각 정리 v2")).toBe("ai-v2");
    expect(slugOf("  --SQL: tuning / JOIN!!  ")).toBe("sql-tuning-join");
  });

  it("남는 글자가 없으면 빈 문자열, 주소는 id만", () => {
    expect(slugOf("생각 정리")).toBe("");
    expect(slugOf(null)).toBe("");
    expect(expectedPublicPath("생각 정리", "4a8e91c2-55aa-4def-9001-910b77889900")).toBe("/p/4a8e91c2");
  });

  it("60자에서 자르고 끝 하이픈을 지운다", () => {
    const s = slugOf(`${"a".repeat(59)} b`);
    expect(s).toBe("a".repeat(59));
    expect(expectedPublicPath("SQL tuning", "4a8e91c2-55aa-4def-9001-910b77889900")).toBe("/p/sql-tuning-4a8e91c2");
  });
});
