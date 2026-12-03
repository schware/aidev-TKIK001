import { notFound } from "next/navigation";
import { connection } from "next/server";
import { Suspense } from "react";
import { Markdown } from "@/components/Markdown";
import { Icon } from "@/components/ui/Icon";
import { Loading, TagChips, TypeBadge } from "@/components/ui/parts";
import { Time } from "@/components/ui/Time";
import { fetchPublicDocument, fetchPublicList, fetchPublicTags } from "@/lib/backend";
import { idFromKey } from "@/lib/public-key";
import { PublicRail } from "../PublicRail";
import styles from "../public.module.css";

/**
 * 공개 문서 페이지 `/p/{slug}-{id}` (TKIK001-D005, D016). 로그인 없이 읽는다.
 *
 * - 배치(#25, Cobalt Archive 시안): 왼쪽은 공개 Tag·공개 문서 목록, 가운데는 읽기 좋은 폭의 본문.
 * - 서버에서 Spring Boot 공개 API를 부른다(로그인 쿠키 없이). 비공개·없음은 404 화면.
 * - 요청 주소가 정식 주소와 다르면 `src/proxy.ts`가 이 페이지보다 먼저 301로 안내한다.
 * - 본문은 내 문서 화면과 같은 {@link Markdown}으로 그린다(TKIK001-D021). 편집·관리 버튼은 없다(AUTHZ-03).
 */
export default function PublicDocumentPage(props: { params: Promise<{ key: string }> }) {
  return (
    <main className={styles.layout}>
      <Suspense
        fallback={
          <div className={styles.content}>
            <Loading />
          </div>
        }
      >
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
  const [list, tags] = await Promise.all([fetchPublicList({}), fetchPublicTags()]);
  return (
    <>
      <PublicRail tags={tags} total={list.items.length} docs={list.items} selectedTag={null} currentId={doc.id} />
      <div className={styles.content}>
        <article className={styles.article}>
          <title>{`${doc.title} · AI Thinking Archive`}</title>
          <header className={styles.articleHead}>
            <div className={styles.articleBadges}>
              <TypeBadge type={doc.type} label={doc.typeName} />
              <span className={styles.path}>
                <Icon name="globe" size={12} /> {doc.path}
              </span>
            </div>
            <h1 className={styles.articleTitle}>{doc.title}</h1>
            {doc.summary && <p className={styles.articleSummary}>{doc.summary}</p>}
            <div className={styles.articleMeta}>
              <TagChips tags={doc.tags} hrefOf={(t) => `/p?tag=${encodeURIComponent(t)}`} />
              <span>
                갱신 <Time iso={doc.updatedAt} mode="exact" />
              </span>
            </div>
          </header>
          <div className={styles.articleBody}>
            <Markdown source={doc.body} />
          </div>
        </article>
      </div>
    </>
  );
}
