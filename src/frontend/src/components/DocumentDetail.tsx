"use client";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import {
  ApiError,
  archiveDocument,
  getDocument,
  publishDocument,
  unpublishDocument,
  type DocumentView,
} from "@/lib/api";
import { DocumentMeta } from "@/components/DocumentMeta";
import { Markdown } from "@/components/Markdown";
import { PUBLISH_CONFIRM } from "@/lib/documents";
import styles from "@/app/documents/documents.module.css";

type State =
  | { kind: "loading" }
  | { kind: "ready"; doc: DocumentView }
  | { kind: "error"; message: string };

/**
 * 내 문서 상세. 본문은 공개 화면과 같은 렌더링 컴포넌트로 그린다(TKIK001-D021).
 *
 * - 공개: 확인 동작(`window.confirm`)을 거친 뒤에만 API를 부른다(STO-03). 서버도 `confirm: true`가 없으면 거부한다.
 * - 공개 해제·보관도 확인 후 부른다.
 * - 버전 충돌(409)이면 다시 불러오도록 안내한다.
 */
export function DocumentDetail() {
  const { uuid } = useParams<{ uuid: string }>();
  const router = useRouter();
  const [state, setState] = useState<State>({ kind: "loading" });
  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState<string | null>(null);

  useEffect(() => {
    getDocument(uuid)
      .then((doc) => setState({ kind: "ready", doc }))
      .catch((err: unknown) => {
        const message =
          err instanceof ApiError && err.status === 404
            ? "문서가 없습니다."
            : err instanceof ApiError && err.status === 401
              ? "로그인이 필요합니다."
              : err instanceof Error
                ? err.message
                : String(err);
        setState({ kind: "error", message });
      });
  }, [uuid]);

  const run = async (action: () => Promise<DocumentView | void>) => {
    setBusy(true);
    setActionError(null);
    try {
      const doc = await action();
      if (doc) setState({ kind: "ready", doc });
    } catch (err) {
      setActionError(
        err instanceof ApiError && err.status === 409
          ? "다른 곳에서 문서가 먼저 바뀌었습니다. 새로고침한 뒤 다시 해 주세요."
          : err instanceof Error
            ? err.message
            : String(err),
      );
    } finally {
      setBusy(false);
    }
  };

  if (state.kind === "loading") return <main>불러오는 중…</main>;
  if (state.kind === "error")
    return (
      <main>
        <p role="alert">{state.message}</p>
        <Link href="/documents">내 문서</Link>
      </main>
    );

  const doc = state.doc;
  return (
    <main>
      <p>
        <Link href="/documents">← 내 문서</Link>
      </p>
      <DocumentMeta title={doc.title} type={doc.type} tags={doc.tags} summary={doc.summary} scope={doc.scope} />
      {doc.publicPath && (
        <p className={styles.publicLink}>
          공개 주소: <a href={doc.publicPath}>{doc.publicPath}</a>
        </p>
      )}
      <div className={styles.actions}>
        <Link href={`/documents/${doc.uuid}/edit`}>편집</Link>
        {doc.scope === "private" ? (
          <button
            type="button"
            disabled={busy}
            onClick={() => {
              if (window.confirm(PUBLISH_CONFIRM)) void run(() => publishDocument(doc.uuid, doc.version));
            }}
          >
            공개
          </button>
        ) : (
          <button
            type="button"
            disabled={busy}
            onClick={() => {
              if (window.confirm("공개를 해제합니다. 공개 주소는 바로 열리지 않게 됩니다.")) {
                void run(() => unpublishDocument(doc.uuid, doc.version));
              }
            }}
          >
            공개 해제
          </button>
        )}
        <button
          type="button"
          className={styles.danger}
          disabled={busy}
          onClick={() => {
            if (window.confirm("이 문서를 보관합니다. 목록과 공개 주소에서 사라집니다.")) {
              void run(async () => {
                await archiveDocument(doc.uuid);
                router.push("/documents");
              });
            }
          }}
        >
          보관
        </button>
      </div>
      {actionError && <p role="alert">{actionError}</p>}
      <Markdown source={doc.body} />
    </main>
  );
}
