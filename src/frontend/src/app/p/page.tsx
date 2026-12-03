import type { Metadata } from "next";
import Link from "next/link";
import { connection } from "next/server";
import { Suspense } from "react";
import { DocumentList } from "@/components/DocumentList";
import { Icon } from "@/components/ui/Icon";
import { Box, EmptyState, Flash, Loading } from "@/components/ui/parts";
import { fetchPublicList, fetchPublicTags } from "@/lib/backend";
import { INTRO } from "@/lib/home";
import { SEARCH_HINT } from "@/lib/search";
import { PublicRail } from "./PublicRail";
import styles from "./public.module.css";

export const metadata: Metadata = { title: "공개 아카이브" };

/**
 * 공개 문서 목록 `/p` (비로그인, TKIK001-D024). 왼쪽은 공개 Tag 모아보기, 가운데는 검색과 목록(#25).
 *
 * - 서버에서 Spring Boot 공개 API를 부른다(로그인 쿠키 없이). 공개 문서만 나온다(T-10).
 * - 검색창은 일반 GET 폼이라 JavaScript 없이도 동작한다(`?tag=`, `?q=`).
 */
export default function PublicListPage(props: { searchParams: Promise<{ tag?: string; q?: string }> }) {
  return (
    <main className={styles.layout}>
      <Suspense
        fallback={
          <div className={styles.content}>
            <Loading />
          </div>
        }
      >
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
  const filtered = Boolean(q || tag);
  const [list, tags, all] = await Promise.all([
    fetchPublicList({ tag: tag ?? undefined, q }),
    fetchPublicTags(),
    // "전체 (n)" 칩용. 거르지 않았으면 같은 목록을 쓴다.
    filtered ? fetchPublicList({}) : null,
  ]);
  const total = all ? all.items.length : list.items.length;
  return (
    <>
      <PublicRail tags={tags} total={total} selectedTag={tag} />
      <div className={styles.content}>
        <header className={styles.listHead}>
          <h1 className={styles.listTitle}>공개 아카이브</h1>
          <p className={styles.listIntro}>{INTRO}</p>
        </header>
        <form className={styles.search} role="search" method="get" action="/p">
          <label className={styles.searchBox}>
            <Icon name="search" />
            <input type="search" name="q" defaultValue={q} maxLength={100} placeholder="공개 문서 제목·요약·Tag 검색" aria-label="검색어" />
          </label>
          {tag && <input type="hidden" name="tag" value={tag} />}
          <button type="submit">검색</button>
          {filtered && <Link href="/p">조건 지우기</Link>}
        </form>
        <p className={styles.hint}>{SEARCH_HINT}</p>
        <div className={styles.listBox}>
          {list.error && <Flash tone="warning">{list.error}</Flash>}
          <Box title={tag ? `#${tag} · ${list.items.length}건` : `공개 문서 ${list.items.length}건`} padded={false}>
            {!list.error && list.items.length === 0 ? (
              <EmptyState icon={filtered ? "search" : "inbox"} title={filtered ? "찾는 문서가 없습니다" : "아직 공개한 글이 없습니다"} />
            ) : (
              <DocumentList
                items={list.items.map((d) => ({
                  key: d.id,
                  href: d.path,
                  title: d.title,
                  type: d.type,
                  typeName: d.typeName,
                  summary: d.summary,
                  tags: d.tags,
                  updatedAt: d.updatedAt,
                }))}
                tagHref={(t) => `/p?tag=${encodeURIComponent(t)}`}
              />
            )}
          </Box>
        </div>
      </div>
    </>
  );
}
