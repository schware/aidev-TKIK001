import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ConfirmDialog } from "./ConfirmDialog";

afterEach(cleanup);

/** 공개·보관 확인 창 (STO-03): 확인을 눌러야만 동작을 부른다. */
describe("확인 창", () => {
  it("확인을 누르면 onConfirm, 취소를 누르면 onClose", () => {
    const onConfirm = vi.fn();
    const onClose = vi.fn();
    render(
      <ConfirmDialog open title="문서를 공개할까요?" message="설명" confirmLabel="문서 공개하기" onConfirm={onConfirm} onClose={onClose} />,
    );
    fireEvent.click(screen.getByText("취소"));
    expect(onClose).toHaveBeenCalledTimes(1);
    expect(onConfirm).not.toHaveBeenCalled();
    fireEvent.click(screen.getByText("문서 공개하기"));
    expect(onConfirm).toHaveBeenCalledTimes(1);
  });

  it("닫혀 있으면 열리지 않는다", () => {
    const { container } = render(
      <ConfirmDialog open={false} title="t" message="m" confirmLabel="ok" onConfirm={() => {}} onClose={() => {}} />,
    );
    expect(container.querySelector("dialog")?.hasAttribute("open")).toBe(false);
  });
});
