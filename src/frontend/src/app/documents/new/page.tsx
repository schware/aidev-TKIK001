"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { DocumentForm } from "@/components/DocumentForm";

/**
 * 새 문서. 저장하면 문서 화면으로 간다. 새 문서는 항상 비공개다(ARC-05).
 *
 * Next.js(cacheComponents)는 최근 화면을 입력값째 보존한다(Next.js 문서 "Preserving UI state").
 * 그래서 저장에 성공하면 폼의 key를 바꿔 빈 폼으로 되돌린다. 다음에 "새 문서 작성"을 눌러도 앞 문서의 값이 남지 않는다.
 * 저장하지 않고 다른 화면에 다녀오면 쓰던 내용은 남는다(쓰던 글을 잃지 않게).
 */
export default function NewDocumentPage() {
  const router = useRouter();
  const [formKey, setFormKey] = useState(0);
  return (
    <main>
      <h1 className="visually-hidden">새 문서</h1>
      <DocumentForm
        key={formKey}
        initial={null}
        cancelHref="/documents"
        onSaved={(doc) => {
          setFormKey((k) => k + 1);
          router.push(`/documents/${doc.uuid}`);
        }}
      />
    </main>
  );
}
