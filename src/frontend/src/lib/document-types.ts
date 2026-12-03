"use client";

/**
 * 문서 유형 목록을 브라우저에서 한 번 받아 나눠 쓴다 (TKIK001-D033).
 *
 * 유형은 DB 공통코드라 화면 코드에 목록을 두지 않는다. 관리 화면에서 바꾸면 {@link reloadDocumentTypes}로 다시 받는다.
 * 공개 화면(비로그인)은 이 목록을 쓰지 않고 응답의 `typeName`을 쓴다(유형 목록 API는 소유자만, 결론 7).
 */

import { useEffect, useState } from "react";
import { listDocumentTypes, type DocumentTypeDef } from "./api";

let cache: Promise<DocumentTypeDef[]> | null = null;

/**
 * 유형 목록을 받는다. 이미 받았으면 같은 결과를 쓴다.
 *
 * @returns 순서대로 정렬된 목록 (사용 중지 포함)
 */
export function loadDocumentTypes(): Promise<DocumentTypeDef[]> {
  if (!cache) {
    cache = listDocumentTypes().catch((err: unknown) => {
      cache = null; // 실패는 기억하지 않는다. 다음에 다시 받는다.
      throw err;
    });
  }
  return cache;
}

/**
 * 유형 목록을 다시 받는다 (관리 화면에서 바꾼 뒤).
 *
 * @returns 새 목록
 */
export function reloadDocumentTypes(): Promise<DocumentTypeDef[]> {
  cache = null;
  return loadDocumentTypes();
}

/**
 * 유형 목록 hook. 받기 전이나 실패하면 null이다. 실패는 console에 남긴다.
 *
 * @param enabled false면 받지 않는다(로그인 전 등)
 * @returns 목록 또는 null
 */
export function useDocumentTypes(enabled = true): DocumentTypeDef[] | null {
  const [types, setTypes] = useState<DocumentTypeDef[] | null>(null);
  useEffect(() => {
    if (!enabled) return;
    let alive = true;
    loadDocumentTypes()
      .then((t) => alive && setTypes(t))
      .catch((err: unknown) => console.error("[document-types] load failed", err));
    return () => {
      alive = false;
    };
  }, [enabled]);
  return types;
}
