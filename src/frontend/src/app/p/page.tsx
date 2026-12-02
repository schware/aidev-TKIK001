import Link from "next/link";
import { connection } from "next/server";
import { Suspense } from "react";
import { TagCloud } from "@/components/TagCloud";
import { fetchPublicList, fetchPublicTags } from "@/lib/backend";
import { TYPE_LABELS } from "@/lib/documents";
import { SEARCH_HINT } from "@/lib/search";
import styles from "@/app/documents/documents.module.css";

/**
 * 공개 문서 목록 `/p` (비로그인, TKIK001-D024). Tag 모아보기와 검색(`?tag=`, `?q=`)이 같은 화면에 있다.
 *
 * - 서버에서 Spring Boot 공개 API를 부른다(로그인 쿠키 없이). 공개 문서만 나온다(T-10).
 * - 검색창은 일반 GET 폼이라 JavaScript 없이도 동작한다.
 */
export default function PublicListPage(props: { searchParams: Promise<{ tag?: string; q?: string }> }) {
  return (
    <main>
      <h1>공개 문서</h1>
      <Suspense fallback={<p>불러오는 중…</p>}>
        <PublicList searchParams={props.searchParams} />
      </Suspense>
    </main>
  );
}

async function PublicList({ searchParams }: { searchParams: Promise<{ tag?: string; q?: string }> }) {
  await connection();
  const sp = await searchParams;
  const tag = typeof sp.tag === "string" && sp.tag ? sp.tag : null;
  const q = typeof sp.q === "string" ? sp.q : "";
  const [list, tags] = await Promise.all([fetchPublicList({ tag: tag ?? undefined, q }), fetchPublicTags()]);

  return (
    <>
      <form className={styles.search} role="search" method="get" action="/p">
        <input type="search" name="q" defaultValue={q} maxLength={100} placeholder="검색" aria-label="검색어" />
        {tag && <input type="hidden" name="tag" value={tag} />}
        <button type="submit">검색</button>
        {(q || tag) && <Link href="/p">전체 보기</Link>}
      </form>
      <p className={styles.hint}>{SEARCH_HINT}</p>
      {list.error && <p role="alert">{list.error}</p>}
      <TagCloud
        tags={tags}
        selected={tag}
        hrefOf={(t) => (tag?.toLowerCase() === t.toLowerCase() ? "/p" : `/p?tag=${encodeURIComponent(t)}`)}
      />
      {!list.error && list.items.length === 0 && <p>{q || tag ? "찾는 문서가 없습니다." : "아직 공개 문서가 없습니다."}</p>}
      <ul className={styles.list}>
        {list.items.map((d) => (
          <li key={d.id}>
            <a href={d.path} className={styles.title}>
              {d.title}
            </a>
            <span className={styles.info}>
              {TYPE_LABELS[d.type]} · {new Date(d.updatedAt).toLocaleDateString("ko-KR")}
            </span>
            {d.summary && <span className={styles.info}>{d.summary}</span>}
            {d.tags.length > 0 && <span className={styles.tags}>{d.tags.join(", ")}</span>}
          </li>
        ))}
      </ul>
    </>
  );
}
