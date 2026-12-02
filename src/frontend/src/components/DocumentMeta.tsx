import type { DocumentType } from "@/lib/api";
import { TYPE_LABELS } from "@/lib/documents";
import styles from "./document-meta.module.css";

/**
 * 문서 제목·유형·Tag·요약을 보여 준다.
 *
 * 값은 Markdown으로 그리지 않고 React의 기본 escape로 글자 그대로 보여 준다(TKIK001-D021 결론 4, SEC-05).
 *
 * @param props.title   제목
 * @param props.type    유형
 * @param props.tags    Tag 목록
 * @param props.summary 요약. 없으면 보이지 않는다
 * @param props.scope   공개 범위. 주면 "공개" 표시를 붙인다
 */
export function DocumentMeta(props: {
  title: string;
  type: DocumentType;
  tags: readonly string[];
  summary: string | null;
  scope?: "private" | "public";
}) {
  return (
    <header className={styles.meta}>
      <h1 className={styles.title}>{props.title}</h1>
      <p className={styles.line}>
        <span className={styles.type}>{TYPE_LABELS[props.type] ?? props.type}</span>
        {props.scope === "public" && <span className={styles.public}>공개</span>}
        {props.tags.map((t) => (
          <span key={t} className={styles.tag}>
            {t}
          </span>
        ))}
      </p>
      {props.summary && <p className={styles.summary}>{props.summary}</p>}
    </header>
  );
}
