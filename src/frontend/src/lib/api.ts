/**
 * Spring Boot 문서 API를 부르는 함수 모음 (브라우저 전용).
 *
 * 권한 판단은 Spring Boot가 한다(AUTHZ-02, ARC-08). 여기서는 API가 준 결과만 다룬다.
 * GET이 아닌 요청에는 `X-XSRF-TOKEN` 헤더를 붙인다(SEC-03).
 * 401(로그인이 끝남)은 여기 한곳에서 알린다(`auth-events.ts` → `session.ts`가 머리글·안내를 바꾼다, #38).
 */

import { notifyUnauthorized } from "./auth-events";
import type { PublicListItem } from "./backend";

/** 소유자 문서 목록의 한 줄 (Spring Boot `DocumentSummary`) */
export type DocumentSummary = {
  uuid: string;
  scope: "private" | "public";
  title: string;
  type: DocumentType;
  summary: string | null;
  tags: string[];
  version: number;
  updatedAt: string;
};

/** 소유자 문서 (Spring Boot `DocumentView`) */
export type DocumentView = DocumentSummary & {
  body: string;
  createdAt: string;
  publicPath: string | null;
};

/**
 * 문서 유형 코드 (TKIK001-D033). 유형은 DB 공통코드라 화면 코드에 목록을 두지 않는다.
 * 목록·표시 이름·본문 틀은 {@link listDocumentTypes}로 받는다(`src/lib/document-types.ts`).
 */
export type DocumentType = string;

/** 문서 유형 한 줄 (Spring Boot `DocumentTypeView`, TKIK001-D033) */
export type DocumentTypeDef = {
  code: string;
  displayName: string;
  bodyTemplate: string;
  sortOrder: number;
  /** `Y`: 새 문서에서 고를 수 있음, `N`: 사용 중지(지우지 않는다, 결론 2) */
  useYn: "Y" | "N";
};

/** 유형 추가·수정 입력. 수정할 때 `code`는 무시된다(코드는 바꾸지 않는다). */
export type DocumentTypeInput = {
  code?: string;
  displayName: string;
  bodyTemplate: string;
  sortOrder?: number;
  useYn: "Y" | "N";
};

/** 생성·수정 입력 (Spring Boot `DocumentInput`). 서버 소유 값은 보내지 않는다(DOC-03). */
export type DocumentInput = {
  title: string;
  type: DocumentType;
  summary: string;
  tags: string[];
  body: string;
  version?: number;
};

/** API 오류. `status`로 401·404·409 등을 나눈다. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly error: string | null,
    message: string,
    readonly currentVersion: number | null = null,
  ) {
    super(message);
  }
}

/**
 * 브라우저 쿠키에서 CSRF 토큰(`XSRF-TOKEN`)을 읽는다.
 * Spring Boot가 `/api/auth/me` 응답에서 이 쿠키를 만든다(SEC-03).
 *
 * @returns 토큰. 쿠키가 없으면 null
 */
export function readCsrfToken(): string | null {
  const match = document.cookie.split("; ").find((c) => c.startsWith("XSRF-TOKEN="));
  return match ? decodeURIComponent(match.substring("XSRF-TOKEN=".length)) : null;
}

/** CSRF 쿠키를 지운다. 다음 요청 전에 `/api/auth/me`로 새로 받는다. */
function clearCsrfCookie(): void {
  document.cookie = "XSRF-TOKEN=; Max-Age=0; path=/";
}

async function ensureCsrfCookie(): Promise<void> {
  if (!readCsrfToken()) {
    await fetch("/api/auth/me", { cache: "no-store" });
  }
}

async function request<T>(method: string, path: string, body?: unknown, retried = false): Promise<T> {
  const headers: Record<string, string> = {};
  if (method !== "GET") {
    await ensureCsrfCookie();
    const token = readCsrfToken();
    if (token) headers["X-XSRF-TOKEN"] = token;
  }
  if (body !== undefined) headers["Content-Type"] = "application/json";
  const res = await fetch(path, {
    method,
    headers,
    cache: "no-store",
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  // 다시 로그인한 뒤 남은 옛 CSRF 토큰이면 403이다. 토큰을 새로 받아 한 번만 다시 보낸다(#38).
  if (res.status === 403 && method !== "GET" && !retried) {
    clearCsrfCookie();
    return request<T>(method, path, body, true);
  }
  if (res.status === 401) {
    clearCsrfCookie();
    notifyUnauthorized(path.split("?")[0]);
  }
  if (res.status === 204) return undefined as T;
  const data: unknown = await res.json().catch(() => null);
  if (!res.ok) {
    const d = (data ?? {}) as { error?: string; message?: string; currentVersion?: number };
    console.error(`[api] ${method} ${path} -> HTTP ${res.status} ${d.error ?? ""}`);
    throw new ApiError(res.status, d.error ?? null, d.message ?? `HTTP ${res.status}`, d.currentVersion ?? null);
  }
  return data as T;
}

/** Tag별 문서 수 (Tag 모아보기) */
export type TagCount = { tag: string; count: number };

/**
 * 공개 문서 목록 (브라우저에서, 비로그인과 같은 공개 API, TKIK001-D024). 홈의 방문자 화면이 쓴다.
 * 로그인 쿠키가 같이 가도 공개 API는 공개 문서만 준다(T-07).
 */
export const listPublicDocuments = () => request<PublicListItem[]>("GET", "/api/public/documents");
/** 공개 문서의 Tag별 문서 수 (공개 API) */
export const listPublicTags = () => request<TagCount[]>("GET", "/api/public/tags");

/**
 * 내 문서 목록 (보관 제외). Tag·검색어로 좁힐 수 있다(TKIK001-D025). 검색어 규칙에 맞지 않으면 ApiError 400.
 *
 * @param filter.tag Tag 하나 (전체 일치)
 * @param filter.q   검색어 (제목·요약·Tag, 2글자 이상 단어, 모든 단어 포함)
 */
export const listDocuments = (filter: { tag?: string; q?: string } = {}) => {
  const params = new URLSearchParams();
  if (filter.tag) params.set("tag", filter.tag);
  if (filter.q) params.set("q", filter.q);
  const qs = params.toString();
  return request<DocumentSummary[]>("GET", `/api/documents${qs ? `?${qs}` : ""}`);
};
/** 내 문서의 Tag별 문서 수 */
export const listOwnerTags = () => request<TagCount[]>("GET", "/api/documents/tags");
/** 내 문서 하나 (본문 포함) */
export const getDocument = (uuid: string) => request<DocumentView>("GET", `/api/documents/${encodeURIComponent(uuid)}`);
/** 새 문서. 항상 비공개로 만들어진다(ARC-05). */
export const createDocument = (input: DocumentInput) => request<DocumentView>("POST", "/api/documents", input);
/** 문서 수정. `version`이 다르면 409(ApiError.status). */
export const updateDocument = (uuid: string, input: DocumentInput) =>
  request<DocumentView>("PUT", `/api/documents/${encodeURIComponent(uuid)}`, input);
/** 공개 (STO-03). 확인 동작을 거친 뒤에만 부른다. */
export const publishDocument = (uuid: string, version: number) =>
  request<DocumentView>("POST", `/api/documents/${encodeURIComponent(uuid)}/publish`, { version, confirm: true });
/** 공개 해제 */
export const unpublishDocument = (uuid: string, version: number) =>
  request<DocumentView>("POST", `/api/documents/${encodeURIComponent(uuid)}/unpublish`, { version });
/** 보관 (STO-05) */
export const archiveDocument = (uuid: string) =>
  request<void>("POST", `/api/documents/${encodeURIComponent(uuid)}/archive`);
/** 쿼리의 테이블 이름 후보 (TKIK001-D020). 저장하지 않는다. */
export const sqlTables = (sql: string) =>
  request<{ tables: string[]; parsed: boolean }>("POST", "/api/tools/sql-tables", { sql });

/** 문서 유형 목록 (사용 중지 포함, 순서대로, TKIK001-D033) */
export const listDocumentTypes = () => request<DocumentTypeDef[]>("GET", "/api/document-types");
/** 유형 추가. 같은 코드가 있으면 409(`type_exists`) */
export const createDocumentType = (input: DocumentTypeInput) =>
  request<DocumentTypeDef>("POST", "/api/document-types", input);
/** 유형 수정 (표시 이름·본문 틀·순서·사용 여부). 지우는 API는 없다. */
export const updateDocumentType = (code: string, input: DocumentTypeInput) =>
  request<DocumentTypeDef>("PUT", `/api/document-types/${encodeURIComponent(code)}`, input);

/** Re-index 보고서 (Spring Boot `ReindexReport`, TKIK001-D029). 제목·본문은 없다. */
export type ReindexReport = {
  status: "OK" | "FAILED";
  startedAt: string;
  finishedAt: string;
  scanned: number;
  added: number;
  updated: number;
  removed: { uuid: string; path: string }[];
  errors: { path: string; uuid: string | null; reason: string }[];
  /** 유형 표에 없어 새로 등록한 유형 코드 (TKIK001-D033 결론 6) */
  registeredTypes: string[];
};

/** Git 이력 상태 (Spring Boot `DocumentHistory.Status`, TKIK001-D026·D027) */
export type GitStatus = {
  available: boolean;
  uncommittedFiles: number;
  lastCommitAt: string | null;
  lastFailure: string | null;
  lastFailureAt: string | null;
};

/** 관리 상태 (Spring Boot `AdminController.Status`, OPS-07). 볼 때 계산한다. */
export type AdminStatus = {
  version: string;
  schemaVersion: string;
  serverTime: string;
  indexedDocuments: number;
  git: GitStatus;
  lastReindex: ReindexReport | null;
};

/** 관리 상태 */
export const getAdminStatus = () => request<AdminStatus>("GET", "/api/admin/status");
/** Re-index 실행 (TKIK001-D029: 소유자가 누를 때만). 실행 중 문서 저장은 기다린다. */
export const runReindex = () => request<ReindexReport>("POST", "/api/admin/reindex");
/** Git에 남은 변경을 지금 commit (복구 절차, T-19) */
export const commitPending = () => request<GitStatus>("POST", "/api/admin/history/commit");
