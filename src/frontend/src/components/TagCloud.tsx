import styles from "./tag-cloud.module.css";

/**
 * Tag 모아보기 (Tag별 문서 수). 링크 방식(공개 화면)과 버튼 방식(내 문서 화면) 둘 다 쓴다.
 * Tag 이름은 React 기본 escape로 글자 그대로 보인다(SEC-05).
 *
 * @param props.tags     Tag와 개수
 * @param props.selected 지금 고른 Tag. 없으면 null
 * @param props.hrefOf   주면 각 Tag를 링크로 만든다 (서버 화면)
 * @param props.onSelect 주면 각 Tag를 버튼으로 만든다 (브라우저 화면). 같은 Tag를 다시 누르면 null
 * @param props.all      주면 맨 앞에 "전체 (n)" 칩을 둔다(링크 방식). 고른 Tag가 없을 때 강조된다(#30)
 */
export function TagCloud(props: {
  tags: readonly { tag: string; count: number }[];
  selected: string | null;
  hrefOf?: (tag: string) => string;
  onSelect?: (tag: string | null) => void;
  all?: { count: number; href: string };
}) {
  if (props.tags.length === 0) return null;
  return (
    <nav className={styles.cloud} aria-label="Tag 모아보기">
      {props.all && (
        <a href={props.all.href} className={styles.tag} aria-current={props.selected === null ? "true" : undefined}>
          전체 <span className={styles.count}>{props.all.count}</span>
        </a>
      )}
      {props.tags.map(({ tag, count }) => {
        const active = props.selected?.toLowerCase() === tag.toLowerCase();
        const label = (
          <>
            {tag} <span className={styles.count}>{count}</span>
          </>
        );
        return props.hrefOf ? (
          <a key={tag} href={props.hrefOf(tag)} className={styles.tag} aria-current={active ? "true" : undefined}>
            {label}
          </a>
        ) : (
          <button
            key={tag}
            type="button"
            className={styles.tag}
            aria-pressed={active}
            onClick={() => props.onSelect?.(active ? null : tag)}
          >
            {label}
          </button>
        );
      })}
    </nav>
  );
}
