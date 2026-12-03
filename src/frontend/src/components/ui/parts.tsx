import type { ReactNode } from "react";
import { typeClass } from "@/lib/documents";
import { Icon, TypeIcon, type IconName } from "./Icon";
import styles from "./ui.module.css";

/*
 * 화면 공통 부품 (#25). 모든 값은 React의 기본 escape로 글자 그대로 보인다(SEC-05).
 * 서버 화면(공개 목록)과 브라우저 화면이 함께 쓰므로 여기에는 상태(hook)를 두지 않는다.
 */

/**
 * 문서 유형 표시. 기본 4개는 유형마다 색이 다르고, 다른 유형은 기본 색이다(TKIK001-D033 결론 8).
 *
 * @param props.type  유형 코드
 * @param props.label 표시 이름 (공개 응답의 `typeName` 또는 유형 목록). 없으면 코드
 */
export function TypeBadge({ type, label }: { type: string; label?: string }) {
  return (
    <span className={`${styles.badge} ${typeClass(styles, type)}`}>
      <TypeIcon type={type} size={12} />
      {label ?? type}
    </span>
  );
}

/**
 * 공개 범위 표시.
 *
 * @param props.scope 공개 범위
 */
export function ScopeBadge({ scope }: { scope: "private" | "public" }) {
  return scope === "public" ? (
    <span className={`${styles.badge} ${styles.public}`}>
      <Icon name="globe" size={12} />
      공개
    </span>
  ) : (
    <span className={`${styles.badge} ${styles.private}`}>
      <Icon name="lock" size={12} />
      비공개
    </span>
  );
}

/**
 * Tag 칩 목록.
 *
 * @param props.tags   Tag 목록
 * @param props.hrefOf 주면 각 Tag를 링크로 만든다
 */
export function TagChips({ tags, hrefOf }: { tags: readonly string[]; hrefOf?: (tag: string) => string }) {
  if (tags.length === 0) return null;
  return (
    <span className={styles.tags}>
      {tags.map((t) =>
        hrefOf ? (
          <a key={t} href={hrefOf(t)} className={styles.tag}>
            {t}
          </a>
        ) : (
          <span key={t} className={styles.tag}>
            {t}
          </span>
        ),
      )}
    </span>
  );
}

/**
 * 테두리 있는 상자.
 *
 * @param props.title   위쪽 제목 줄 (없으면 제목 줄 없음)
 * @param props.actions 제목 줄 오른쪽에 놓을 것
 * @param props.footer  아래 줄
 * @param props.padded  안쪽 여백을 줄지 (목록이면 false)
 */
export function Box(props: {
  title?: ReactNode;
  actions?: ReactNode;
  footer?: ReactNode;
  padded?: boolean;
  children: ReactNode;
}) {
  return (
    <section className={styles.box}>
      {props.title !== undefined && (
        <header className={styles.boxHeader}>
          <span>{props.title}</span>
          {props.actions}
        </header>
      )}
      {props.padded === false ? props.children : <div className={styles.boxBody}>{props.children}</div>}
      {props.footer && <footer className={styles.boxFooter}>{props.footer}</footer>}
    </section>
  );
}

/**
 * 빈 화면 안내 (아이콘 + 제목 + 한 줄).
 *
 * @param props.icon     아이콘 이름
 * @param props.title    제목
 * @param props.children 설명이나 버튼
 */
export function EmptyState(props: { icon?: IconName; title: string; children?: ReactNode }) {
  return (
    <div className={styles.empty}>
      <Icon name={props.icon ?? "inbox"} size={28} />
      <p className={styles.emptyTitle}>{props.title}</p>
      {props.children && <div className={styles.emptyText}>{props.children}</div>}
    </div>
  );
}

/**
 * 안내 띠. 오류는 화면 읽기 프로그램에 바로 알리도록 `role="alert"`를 붙인다.
 *
 * @param props.tone 경고·오류·알림
 */
export function Flash(props: { tone: "warning" | "error" | "info"; children: ReactNode }) {
  const tone = { warning: styles.flashWarning, error: styles.flashError, info: styles.flashInfo }[props.tone];
  return (
    <div className={`${styles.flash} ${tone}`} role={props.tone === "info" ? "status" : "alert"}>
      <span className={styles.flashIcon}>
        <Icon name={props.tone === "info" ? "clock" : "alert"} />
      </span>
      <div>{props.children}</div>
    </div>
  );
}

/**
 * 화면 제목 줄. 왼쪽에 위치(빵부스러기)와 제목, 오른쪽에 동작 버튼.
 *
 * @param props.title   화면 제목
 * @param props.crumbs  위치 (예: 내 문서 / 제목). 마지막은 링크가 아니다
 * @param props.actions 오른쪽 버튼들
 * @param props.below   제목 아래 줄 (표시·요약 등)
 */
export function PageHeader(props: {
  title: ReactNode;
  crumbs?: { label: string; href?: string }[];
  actions?: ReactNode;
  below?: ReactNode;
}) {
  return (
    <div className={styles.pageHeader}>
      <div>
        {props.crumbs && (
          <nav className={styles.crumbs} aria-label="위치">
            {props.crumbs.map((c, i) => (
              <span key={i}>
                {c.href ? <a href={c.href}>{c.label}</a> : c.label}
                {i < props.crumbs!.length - 1 && " /"}
              </span>
            ))}
          </nav>
        )}
        <h1 className={styles.pageTitle}>{props.title}</h1>
        {props.below}
      </div>
      {props.actions && <div className={styles.actions}>{props.actions}</div>}
    </div>
  );
}

/** 로그인이 필요한 화면에서 로그인하지 않았을 때 보인다. */
export function LoginRequired() {
  return (
    <Box>
      <EmptyState icon="lock" title="로그인이 필요합니다">
        <p>
          이 화면은 소유자만 볼 수 있습니다.{" "}
          <a href="/login" className={`${styles.btn} ${styles.primary} ${styles.small}`}>
            로그인
          </a>
        </p>
      </EmptyState>
    </Box>
  );
}

/** 불러오는 중 표시 */
export function Loading() {
  return <p className={styles.loading}>불러오는 중…</p>;
}

/** 버튼 모양 클래스 이름. `<a>`·`<Link>`를 버튼처럼 보일 때도 쓴다. */
export const btn = {
  base: styles.btn,
  primary: `${styles.btn} ${styles.primary}`,
  danger: `${styles.btn} ${styles.danger}`,
  small: styles.small,
};

/** 배치 클래스 이름 */
export const layout = {
  split: styles.split,
  sideTitle: styles.sideTitle,
  muted: styles.muted,
  note: styles.note,
};
