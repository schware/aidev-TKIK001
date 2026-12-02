"use client";

import { useSyncExternalStore } from "react";
import { exactTime, relativeTime } from "@/lib/time";
import styles from "./ui.module.css";

/** 상대 시각을 다시 계산하는 간격 */
const TICK_MS = 60_000;

let now = Date.now();
const listeners = new Set<() => void>();
let timer: ReturnType<typeof setInterval> | null = null;

/** 1분마다 "지금"을 바꿔 상대 시각("3분 전")이 저절로 바뀌게 한다. 화면에 시각이 없으면 멈춘다. */
function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  if (!timer) {
    now = Date.now();
    timer = setInterval(() => {
      now = Date.now();
      listeners.forEach((l) => l());
    }, TICK_MS);
  }
  return () => {
    listeners.delete(listener);
    if (listeners.size === 0 && timer) {
      clearInterval(timer);
      timer = null;
    }
  };
}

/**
 * 브라우저의 "지금"(밀리초). 서버에서 그릴 때는 null이다.
 * 서버(UTC 컨테이너)와 브라우저의 지역 시각이 섞이지 않게, 시각 글자는 브라우저에서만 만든다.
 */
function useNow(): number | null {
  return useSyncExternalStore(
    subscribe,
    () => now,
    () => null,
  );
}

/**
 * 날짜·시각 (#25 결정: 목록은 상대 시각, 문서 화면은 정확한 시각).
 *
 * - `relative`: "3시간 전". 마우스를 올리면 정확한 시각이 보인다(`title`).
 * - `exact`: "2026-12-02 21:14".
 * - 서버에서 그릴 때는 날짜(UTC)만 보이고, 브라우저에서 지역 시각으로 바뀐다.
 *
 * @param props.iso  서버가 준 시각 (ISO 8601)
 * @param props.mode 상대 시각 / 정확한 시각
 */
export function Time({ iso, mode }: { iso: string; mode: "relative" | "exact" }) {
  const current = useNow();
  const exact = current === null ? iso.slice(0, 10) : exactTime(iso);
  const text = current !== null && mode === "relative" ? relativeTime(iso, current) : exact;
  return (
    <time dateTime={iso} title={exact} className={styles.time}>
      {text}
    </time>
  );
}
