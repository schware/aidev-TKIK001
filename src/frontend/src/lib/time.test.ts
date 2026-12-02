import { describe, expect, it } from "vitest";
import { exactTime, relativeTime } from "./time";

/** #25: 목록은 상대 시각, 문서 화면은 정확한 시각. 지역 시각 기준이라 Date 생성자로 만든다. */
describe("시각 표시", () => {
  const now = new Date(2026, 11, 2, 15, 0, 0).getTime(); // 2026-12-02 15:00 (지역 시각)
  const at = (y: number, m: number, d: number, h = 0, min = 0) => new Date(y, m - 1, d, h, min).toISOString();

  it("정확한 시각은 YYYY-MM-DD HH:mm", () => {
    expect(exactTime(at(2026, 12, 2, 9, 5))).toBe("2026-12-02 09:05");
    expect(exactTime("not a date")).toBe("");
  });

  it("상대 시각: 방금, 분, 시간", () => {
    expect(relativeTime(new Date(now - 30_000).toISOString(), now)).toBe("방금");
    expect(relativeTime(new Date(now - 5 * 60_000).toISOString(), now)).toBe("5분 전");
    expect(relativeTime(at(2026, 12, 2, 12, 0), now)).toBe("3시간 전");
  });

  it("상대 시각: 어제, n일 전, 날짜", () => {
    expect(relativeTime(at(2026, 12, 1, 23, 0), now)).toBe("어제");
    expect(relativeTime(at(2026, 11, 28, 10, 0), now)).toBe("4일 전");
    expect(relativeTime(at(2026, 11, 20, 10, 0), now)).toBe("11월 20일");
    expect(relativeTime(at(2025, 11, 20, 10, 0), now)).toBe("2025년 11월 20일");
  });
});
