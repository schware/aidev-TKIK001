"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { ApiError, listDocuments, type DocumentSummary } from "@/lib/api";
import { TYPE_LABELS } from "@/lib/documents";
import styles from "./documents.module.css";

type State =
  | { kind: "loading" }
  | { kind: "ready"; docs: DocumentSummary[] }
  | { kind: "login" }
  | { kind: "error"; message: string };

/**
 * 내 문서 목록 (보관 제외, 고친 시각 순). 로그인하지 않았으면 로그인 안내만 보인다.
 * 무엇을 보여 줄지는 Spring Boot가 정한다(401이면 아무 문서도 오지 않는다).
 */
export default function DocumentsPage() {
  const [state, setState] = useState<State>({ kind: "loading" });

  useEffect(() => {
    listDocuments()
      .then((docs) => setState({ kind: "ready", docs }))
      .catch((err: unknown) => {
        if (err instanceof ApiError && err.status === 401) setState({ kind: "login" });
        else setState({ kind: "error", message: err instanceof Error ? err.message : String(err) });
      });
  }, []);

  return (
    <main>
      <div className={styles.head}>
        <h1>내 문서</h1>
        <Link href="/documents/new">새 문서</Link>
      </div>
      {state.kind === "loading" && <p>불러오는 중…</p>}
      {state.kind === "login" && (
        <p>
          로그인이 필요합니다. <a href="/api/auth/oauth2/authorization/github">GitHub로 로그인</a>
        </p>
      )}
      {state.kind === "error" && <p role="alert">목록을 불러오지 못했습니다: {state.message}</p>}
      {state.kind === "ready" && state.docs.length === 0 && <p>아직 문서가 없습니다.</p>}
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
