import { notFound } from "next/navigation";
import { connection } from "next/server";
import { Suspense } from "react";
import { DocumentMeta } from "@/components/DocumentMeta";
import { Markdown } from "@/components/Markdown";
import { fetchPublicDocument } from "@/lib/backend";
import { idFromKey } from "@/lib/public-key";

/**
 * 공개 문서 페이지 `/p/{slug}-{id}` (TKIK001-D005, D016). 로그인 없이 읽는다.
 *
 * - 서버에서 Spring Boot 공개 API를 부른다(로그인 쿠키 없이). 비공개·없음은 404 화면.
 * - 요청 주소가 정식 주소와 다르면 `src/proxy.ts`가 이 페이지보다 먼저 301로 안내한다.
 * - 본문은 내 문서 화면과 같은 {@link Markdown}으로 그린다(TKIK001-D021).
 */
export default function PublicDocumentPage(props: { params: Promise<{ key: string }> }) {
  return (
    <main>
      <Suspense fallback={<p>불러오는 중…</p>}>
        <PublicDocumentBody params={props.params} />
      </Suspense>
    </main>
  );
}

async function PublicDocumentBody({ params }: { params: Promise<{ key: string }> }) {
  await connection();
  const { key } = await params;
  const id = idFromKey(key);
  const doc = id ? await fetchPublicDocument(id) : null;
  if (!doc) notFound();
  return (
    <article>
      <DocumentMeta title={doc.title} type={doc.type} tags={doc.tags} summary={doc.summary} />
      <Markdown source={doc.body} />
    </article>
  );
}
