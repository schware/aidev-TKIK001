import Link from "next/link";
import { TagCloud } from "@/components/TagCloud";
import { Time } from "@/components/ui/Time";
import type { PublicListItem, PublicTagCount } from "@/lib/backend";
import { TYPE_LABELS } from "@/lib/documents";
import styles from "./public.module.css";

/**
 * 공개 화면의 왼쪽 칸 (#25, Cobalt Archive 시안): 공개 Tag 모아보기 + 공개된 문서 목록.
 * 공개 API가 준 값만 쓴다. 비공개 문서의 개수·Tag는 나오지 않는다(TKIK001-D024).
 *
 * @param props.tags       공개 Tag와 개수
 * @param props.docs       공개 문서 목록. 없으면(공개 목록 화면) 이 칸을 그리지 않는다
 * @param props.total      공개 문서 전체 수 ("전체 (n)" 칩)
 * @param props.selectedTag 지금 고른 Tag
 * @param props.currentId  지금 읽는 문서 id (강조용)
 */
export function PublicRail(props: {
  tags: readonly PublicTagCount[];
  total: number;
  docs?: readonly PublicListItem[];
  selectedTag: string | null;
  currentId?: string;
}) {
  return (
    <aside className={styles.rail}>
      <section>
        <h2 className={styles.railTitle}>공개 Tag 모아보기</h2>
        {props.tags.length === 0 ? (
          <p className={styles.railNote}>아직 Tag가 없습니다.</p>
        ) : (
          <TagCloud
            all={{ count: props.total, href: "/p" }}
            tags={props.tags}
            selected={props.selectedTag}
            hrefOf={(t) =>
              props.selectedTag?.toLowerCase() === t.toLowerCase() ? "/p" : `/p?tag=${encodeURIComponent(t)}`
            }
          />
        )}
      </section>
      {props.docs && (
      <section>
        <h2 className={styles.railTitle}>공개된 문서 ({props.docs.length}건)</h2>
        {props.docs.length === 0 ? (
          <p className={styles.railNote}>아직 공개한 글이 없습니다.</p>
        ) : (
          <ul className={styles.railList}>
            {props.docs.map((d) => (
              <li key={d.id}>
                <Link
                  href={d.path}
                  className={styles.railItem}
                  aria-current={props.currentId === d.id ? "page" : undefined}
                >
                  <span className={styles.railItemTop}>
                    <span className={`${styles.type} ${styles[d.type] ?? ""}`}>{TYPE_LABELS[d.type]}</span>
                    <Time iso={d.updatedAt} mode="relative" />
                  </span>
                  <span className={styles.railItemTitle}>{d.title}</span>
                </Link>
              </li>
            ))}
          </ul>
        )}
      </section>
      )}
    </aside>
  );
}
