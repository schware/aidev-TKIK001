/**
 * Next.js 서버(공개 페이지, proxy)가 Spring Boot를 직접 부를 때 쓴다. 브라우저에서는 쓰지 않는다.
 *
 * 주소는 Compose 안의 backend 서비스다. 로그인 쿠키를 넘기지 않으므로 항상 비로그인 요청이다.
 */

/** Spring Boot 주소 (`next.config.ts`의 rewrites와 같은 값) */
export const BACKEND_URL = process.env.BACKEND_URL ?? "http://backend:8080";

/** 공개 문서 읽기 API 응답 (Spring Boot `PublicDocument`) */
export type PublicDocument = {
  id: string;
  slug: string;
  path: string;
  title: string;
  type: "thought" | "design" | "decision" | "query";
  summary: string | null;
  tags: string[];
  body: string;
  createdAt: string;
  updatedAt: string;
};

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
