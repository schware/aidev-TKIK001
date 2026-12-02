"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { ApiError, listDocuments, listOwnerTags, type DocumentSummary, type TagCount } from "@/lib/api";
import { TYPE_LABELS } from "@/lib/documents";
import { SEARCH_HINT, SEARCH_REJECTED, searchWarning } from "@/lib/search";
import { TagCloud } from "@/components/TagCloud";
import styles from "./documents.module.css";

type State =
  | { kind: "loading" }
  | { kind: "ready"; docs: DocumentSummary[] }
  | { kind: "login" }
  | { kind: "error"; message: string };

/**
 * 내 문서 목록 (보관 제외, 고친 시각 순). 검색창과 Tag 모아보기로 좁힌다(SRCH-01~03, TKIK001-D025).
 * 로그인하지 않았으면 로그인 안내만 보인다. 무엇을 보여 줄지는 Spring Boot가 정한다.
 */
export default function DocumentsPage() {
  const [state, setState] = useState<State>({ kind: "loading" });
  const [tags, setTags] = useState<TagCount[]>([]);
  const [tag, setTag] = useState<string | null>(null);
  const [input, setInput] = useState("");
  const [q, setQ] = useState("");
  const [warning, setWarning] = useState<string | null>(null);

  const load = useCallback((filter: { tag: string | null; q: string }) => {
    listDocuments({ tag: filter.tag ?? undefined, q: filter.q || undefined })
      .then((docs) => setState({ kind: "ready", docs }))
      .catch((err: unknown) => {
        if (err instanceof ApiError && err.status === 401) setState({ kind: "login" });
        else if (err instanceof ApiError && err.status === 400) setWarning(SEARCH_REJECTED);
        else setState({ kind: "error", message: err instanceof Error ? err.message : String(err) });
      });
  }, []);

  useEffect(() => {
    load({ tag, q });
  }, [load, tag, q]);

  useEffect(() => {
    listOwnerTags()
      .then(setTags)
      .catch(() => setTags([]));
  }, []);

  const submit = () => {
    const w = searchWarning(input);
    setWarning(w);
    if (!w) setQ(input.trim());
  };

  return (
    <main>
      <div className={styles.head}>
        <h1>내 문서</h1>
        <Link href="/documents/new">새 문서</Link>
      </div>
      {state.kind === "login" ? (
        <p>
          로그인이 필요합니다. <a href="/api/auth/oauth2/authorization/github">GitHub로 로그인</a>
        </p>
      ) : (
        <>
          <form
            className={styles.search}
            role="search"
            onSubmit={(e) => {
              e.preventDefault();
              submit();
            }}
          >
            <input
              type="search"
              value={input}
              maxLength={100}
              placeholder="검색 (예: ORDER_ITEM 튜닝)"
              aria-label="검색어"
              onChange={(e) => setInput(e.target.value)}
            />
            <button type="submit">검색</button>
            {(q || tag) && (
              <button
                type="button"
                onClick={() => {
                  setInput("");
                  setQ("");
                  setTag(null);
                  setWarning(null);
                }}
              >
                전체 보기
              </button>
            )}
          </form>
          <p className={styles.hint}>{SEARCH_HINT}</p>
          {warning && <p role="alert">{warning}</p>}
          <TagCloud tags={tags} selected={tag} onSelect={setTag} />
        </>
      )}
      {state.kind === "loading" && <p>불러오는 중…</p>}
      {state.kind === "error" && <p role="alert">목록을 불러오지 못했습니다: {state.message}</p>}
      {state.kind === "ready" && state.docs.length === 0 && (
        <p>{q || tag ? "찾는 문서가 없습니다." : "아직 문서가 없습니다."}</p>
      )}
      {state.kind === "ready" && (
        <ul className={styles.list}>
          {state.docs.map((d) => (
            <li key={d.uuid}>
              <Link href={`/documents/${d.uuid}`} className={styles.title}>
                {d.title}
              </Link>
              <span className={styles.info}>
                {TYPE_LABELS[d.type]}
                {d.scope === "public" && " · 공개"}
                {" · "}
                {new Date(d.updatedAt).toLocaleString("ko-KR")}
              </span>
              {d.tags.length > 0 && <span className={styles.tags}>{d.tags.join(", ")}</span>}
            </li>
          ))}
        </ul>
      )}
    </main>
  );
}
