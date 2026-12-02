import { Suspense } from "react";
import { DocumentDetail } from "@/components/DocumentDetail";

/** 내 문서 상세. 주소의 uuid를 읽는 화면이라 Suspense로 감싼다(Next.js cacheComponents). */
export default function Page() {
  return (
    <Suspense fallback={<main>불러오는 중…</main>}>
      <DocumentDetail />
    </Suspense>
  );
}
