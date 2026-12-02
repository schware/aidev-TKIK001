import { Suspense } from "react";
import { Loading } from "@/components/ui/parts";
import { DocumentEdit } from "@/components/DocumentEdit";

/** 문서 편집. 주소의 uuid를 읽는 화면이라 Suspense로 감싼다(Next.js cacheComponents). */
export default function Page() {
  return (
    <Suspense fallback={<main><Loading /></main>}>
      <DocumentEdit />
    </Suspense>
  );
}
