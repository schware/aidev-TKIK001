"use client";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { ApiError, getDocument, type DocumentView } from "@/lib/api";
import { DocumentPanel } from "./DocumentPanel";
import { Icon } from "./ui/Icon";
import { Flash, Loading, LoginRequired } from "./ui/parts";
import styles from "./document-detail.module.css";

type State =
  | { kind: "loading" }
  | { kind: "ready"; doc: DocumentView }
  | { kind: "error"; message: string; login: boolean };

/**
 * 내 문서 하나를 화면 전체로 본다 (`/documents/{uuid}`). 내용은 {@link DocumentPanel}이 그린다.
 * 작업 화면(`/documents`)의 오른쪽 칸과 같은 모양이다. 좁은 화면에서 목록을 누르면 이 화면으로 온다.
 */
export function DocumentDetail() {
  const { uuid } = useParams<{ uuid: string }>();
  const router = useRouter();
  const [state, setState] = useState<State>({ kind: "loading" });

  useEffect(() => {
    getDocument(uuid)
      .then((doc) => setState({ kind: "ready", doc }))
      .catch((err: unknown) => {
        const login = err instanceof ApiError && err.status === 401;
        const message =
          err instanceof ApiError && err.status === 404
            ? "문서가 없습니다."
            : err instanceof Error
              ? err.message
              : String(err);
        setState({ kind: "error", message, login });
      });
  }, [uuid]);

  return (
    <main className={styles.page}>
      <Link href="/documents" className={styles.back}>
        <Icon name="arrowLeft" />내 문서
      </Link>
      {state.kind === "loading" && <Loading />}
      {state.kind === "error" && (state.login ? <LoginRequired /> : <Flash tone="error">{state.message}</Flash>)}
      {state.kind === "ready" && (
        <DocumentPanel
          doc={state.doc}
          onChange={(doc) => setState({ kind: "ready", doc })}
          onArchived={() => router.push("/documents")}
        />
      )}
    </main>
  );
}
