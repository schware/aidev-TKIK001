import { cleanup, fireEvent, render } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { TagCloud } from "./TagCloud";

afterEach(cleanup);

describe("TagCloud", () => {
  it("Tag와 개수를 보이고, Tag 이름은 글자 그대로(escape)", () => {
    const evil = "<img src=x onerror=alert(1)>";
    const { container } = render(<TagCloud tags={[{ tag: evil, count: 2 }]} selected={null} onSelect={() => {}} />);
    expect(container.querySelector("img")).toBeNull();
    expect(container.textContent).toContain(evil);
    expect(container.textContent).toContain("2");
  });

  it("버튼 방식: 누르면 선택, 같은 Tag를 다시 누르면 해제", () => {
    const onSelect = vi.fn();
    const { getByRole, rerender } = render(
      <TagCloud tags={[{ tag: "ORDER_ITEM", count: 1 }]} selected={null} onSelect={onSelect} />,
    );
    fireEvent.click(getByRole("button"));
    expect(onSelect).toHaveBeenLastCalledWith("ORDER_ITEM");
    rerender(<TagCloud tags={[{ tag: "ORDER_ITEM", count: 1 }]} selected="order_item" onSelect={onSelect} />);
    fireEvent.click(getByRole("button"));
    expect(onSelect).toHaveBeenLastCalledWith(null);
  });

  it("링크 방식: 주소를 만든다", () => {
    const { getByRole } = render(
      <TagCloud tags={[{ tag: "dbo.Orders", count: 1 }]} selected={null} hrefOf={(t) => `/p?tag=${encodeURIComponent(t)}`} />,
    );
    expect(getByRole("link").getAttribute("href")).toBe("/p?tag=dbo.Orders");
  });
});
