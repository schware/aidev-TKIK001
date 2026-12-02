"use client";

import { useRouter } from "next/navigation";
import { DocumentForm } from "@/components/DocumentForm";

/** 새 문서. 저장하면 문서 화면으로 간다. 새 문서는 항상 비공개다(ARC-05). */
export default function NewDocumentPage() {
  const router = useRouter();
  return (
    <main>
      <h1 className="visually-hidden">새 문서</h1>
      <DocumentForm initial={null} cancelHref="/documents" onSaved={(doc) => router.push(`/documents/${doc.uuid}`)} />
    </main>
  );
}
