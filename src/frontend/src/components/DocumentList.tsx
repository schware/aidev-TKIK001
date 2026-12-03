import Link from "next/link";
import { typeClass } from "@/lib/documents";
import { TypeIcon } from "./ui/Icon";
import { ScopeBadge, TagChips, TypeBadge } from "./ui/parts";
import { Time } from "./ui/Time";
import styles from "./document-list.module.css";

/** 목록 한 줄에 필요한 값 (내 문서·공개 문서 공통) */
export type DocumentListItem = {
  key: string;
  href: string;
  title: string;
  /** 유형 코드 */
  type: string;
  /** 유형 표시 이름 (TKIK001-D033). 없으면 코드 */
  typeName?: string;
  summary: string | null;
  tags: readonly string[];
  updatedAt: string;
  /** 주면 공개·비공개 표시를 붙인다(내 문서 목록). 공개 목록에서는 주지 않는다. */
  scope?: "private" | "public";
};

/**
 * 문서 목록 (#25). 한 줄: 유형 아이콘, 제목, 표시, 고친 시각(상대), 요약 한 줄, Tag.
 *
 * 홈·내 문서·공개 문서가 같이 쓴다. 값은 React 기본 escape로 글자 그대로 보인다(SEC-05).
 * 비공개 정보가 섞이지 않게 하는 것은 부르는 쪽이 고른 API의 몫이다(D024: 공개 화면은 공개 API만).
 *
 * @param props.items  목록
 * @param props.tagHref 주면 Tag를 링크로 만든다
 */
export function DocumentList(props: { items: readonly DocumentListItem[]; tagHref?: (tag: string) => string }) {
  return (
    <ul className={styles.list}>
      {props.items.map((d) => (
        <li key={d.key} className={styles.row}>
          <span className={`${styles.icon} ${typeClass(styles, d.type)}`}>
            <TypeIcon type={d.type} />
          </span>
          <div className={styles.main}>
            <div className={styles.titleLine}>
              <Link href={d.href} className={styles.title}>
                {d.title}
              </Link>
              <TypeBadge type={d.type} label={d.typeName} />
              {d.scope && <ScopeBadge scope={d.scope} />}
            </div>
            {d.summary && <p className={styles.summary}>{d.summary}</p>}
            {d.tags.length > 0 && (
              <div className={styles.tags}>
                <TagChips tags={d.tags} hrefOf={props.tagHref} />
              </div>
            )}
          </div>
          <span className={styles.when}>
            <Time iso={d.updatedAt} mode="relative" />
          </span>
        </li>
      ))}
    </ul>
  );
}
