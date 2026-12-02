"use client";

import { useParams, useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { ApiError, getDocument, type DocumentView } from "@/lib/api";
import { DocumentForm } from "@/components/DocumentForm";
import { Flash, Loading, LoginRequired, PageHeader } from "@/components/ui/parts";

/**
 * 문서 편집. 저장하면 상세 화면으로 간다. 공개 범위는 여기서 바꾸지 않는다(상세 화면의 공개·공개 해제).
 *
 * Next.js(cacheComponents)는 최근 화면을 입력값째 보존하고, 화면이 다시 보일 때 문서를 다시 읽는다.
 * 폼의 key를 `uuid:version`으로 두어, 다시 읽은 문서가 그사이 바뀌었으면(저장·공개) 폼을 새 값으로 다시 만든다.
 * 바뀌지 않았으면 쓰던 내용은 그대로 남는다.
 */
export function DocumentEdit() {
  const { uuid } = useParams<{ uuid: string }>();
  const router = useRouter();
  const [doc, setDoc] = useState<DocumentView | null>(null);
  const [error, setError] = useState<{ message: string; login: boolean } | null>(null);

  useEffect(() => {
    getDocument(uuid)
      .then(setDoc)
      .catch((err: unknown) =>
        setError({
          message: err instanceof Error ? err.message : String(err),
          login: err instanceof ApiError && err.status === 401,
        }),
      );
  }, [uuid]);

  if (error)
    return (
      <main>
        <PageHeader title="편집" crumbs={[{ label: "내 문서", href: "/documents" }]} />
        {error.login ? <LoginRequired /> : <Flash tone="error">불러오지 못했습니다: {error.message}</Flash>}
      </main>
    );
  if (!doc)
    return (
      <main>
        <Loading />
      </main>
    );
  return (
    <main>
      <h1 className="visually-hidden">편집: {doc.title}</h1>
      <DocumentForm
        key={`${doc.uuid}:${doc.version}`}
        initial={doc}
        cancelHref={`/documents/${doc.uuid}`}
        onSaved={(saved) => router.push(`/documents/${saved.uuid}`)}
      />
    </main>
  );
}
