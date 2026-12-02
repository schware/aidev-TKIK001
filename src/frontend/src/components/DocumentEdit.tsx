"use client";

import { useParams, useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { getDocument, type DocumentView } from "@/lib/api";
import { DocumentForm } from "@/components/DocumentForm";

/** 문서 편집. 저장하면 상세 화면으로 간다. 공개 범위는 여기서 바꾸지 않는다(상세 화면의 공개·공개 해제). */
export function DocumentEdit() {
  const { uuid } = useParams<{ uuid: string }>();
  const router = useRouter();
  const [doc, setDoc] = useState<DocumentView | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    getDocument(uuid)
      .then(setDoc)
      .catch((err: unknown) => setError(err instanceof Error ? err.message : String(err)));
  }, [uuid]);

  if (error) return <main role="alert">불러오지 못했습니다: {error}</main>;
  if (!doc) return <main>불러오는 중…</main>;
  return (
    <main>
      <h1>편집</h1>
      <DocumentForm initial={doc} onSaved={(saved) => router.push(`/documents/${saved.uuid}`)} />
    </main>
  );
}
