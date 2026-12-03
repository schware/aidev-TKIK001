/**
 * Next.js 서버(공개 페이지, proxy)가 Spring Boot를 직접 부를 때 쓴다. 브라우저에서는 쓰지 않는다.
 *
 * 주소는 Compose 안의 backend 서비스다. 로그인 쿠키를 넘기지 않으므로 항상 비로그인 요청이다.
 */

import { SEARCH_REJECTED } from "./search";

/** Spring Boot 주소 (`next.config.ts`의 rewrites와 같은 값) */
export const BACKEND_URL = process.env.BACKEND_URL ?? "http://backend:8080";

/** 공개 문서 읽기 API 응답 (Spring Boot `PublicDocument`) */
export type PublicDocument = {
  id: string;
  slug: string;
  path: string;
  title: string;
  /** 유형 코드 (TKIK001-D033) */
  type: string;
  /** 유형 표시 이름 (TKIK001-D033 결론 8) */
  typeName: string;
  summary: string | null;
  tags: string[];
  body: string;
  createdAt: string;
  updatedAt: string;
};

/** 공개 문서 목록의 한 줄 (Spring Boot `PublicListItem`). 본문 없음. */
export type PublicListItem = Omit<PublicDocument, "slug" | "body">;

/** Tag별 문서 수 */
export type PublicTagCount = { tag: string; count: number };

/**
 * 공개 문서 목록·검색 (TKIK001-D024, D025).
 *
 * @param filter.tag Tag 하나
 * @param filter.q   검색어
 * @returns 목록, 또는 검색어가 규칙에 맞지 않을 때 서버의 안내(400)
 * @throws Error 그 밖의 Spring Boot 오류
 */
export async function fetchPublicList(filter: { tag?: string; q?: string }): Promise<
  { items: PublicListItem[]; error: null } | { items: []; error: string }
> {
  const params = new URLSearchParams();
  if (filter.tag) params.set("tag", filter.tag);
  if (filter.q) params.set("q", filter.q);
  const res = await fetch(`${BACKEND_URL}/api/public/documents?${params.toString()}`, { cache: "no-store" });
  if (res.status === 400) {
    return { items: [], error: SEARCH_REJECTED };
  }
  if (!res.ok) {
    console.error(`[public] list backend HTTP ${res.status}`);
    throw new Error(`backend HTTP ${res.status}`);
  }
  return { items: (await res.json()) as PublicListItem[], error: null };
}

/**
 * 공개 문서의 Tag별 문서 수 (TKIK001-D024).
 *
 * @returns 많은 순
 * @throws Error Spring Boot 오류
 */
export async function fetchPublicTags(): Promise<PublicTagCount[]> {
  const res = await fetch(`${BACKEND_URL}/api/public/tags`, { cache: "no-store" });
  if (!res.ok) {
    console.error(`[public] tags backend HTTP ${res.status}`);
    throw new Error(`backend HTTP ${res.status}`);
  }
  return (await res.json()) as PublicTagCount[];
}

/**
 * 공개 문서 하나를 가져온다 (AUTHZ-03).
 *
 * @param id UUID 앞 8자리 또는 전체 UUID
 * @returns 문서. 없거나 비공개면 null
 * @throws Error Spring Boot가 404가 아닌 오류를 줄 때
 */
export async function fetchPublicDocument(id: string): Promise<PublicDocument | null> {
  const res = await fetch(`${BACKEND_URL}/api/public/documents/${encodeURIComponent(id)}`, { cache: "no-store" });
  if (res.status === 404) return null;
  if (!res.ok) {
    console.error(`[public] backend HTTP ${res.status}`);
    throw new Error(`backend HTTP ${res.status}`);
  }
  return (await res.json()) as PublicDocument;
}
