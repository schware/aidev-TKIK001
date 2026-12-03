"use client";

import { useRouter } from "next/navigation";
import { useCallback, useEffect, useState } from "react";
import { DocumentPanel } from "@/components/DocumentPanel";
import { TagCloud } from "@/components/TagCloud";
import { Icon } from "@/components/ui/Icon";
import { EmptyState, Flash, Loading, LoginRequired, ScopeBadge, TagChips } from "@/components/ui/parts";
import { Time } from "@/components/ui/Time";
import {
  ApiError,
  getDocument,
  listDocuments,
  listOwnerTags,
  type DocumentSummary,
  type DocumentType,
  type DocumentTypeDef,
  type DocumentView,
  type TagCount,
} from "@/lib/api";
import { typeClass, typeName } from "@/lib/documents";
import { useDocumentTypes } from "@/lib/document-types";
import { SEARCH_HINT, SEARCH_REJECTED, searchWarning } from "@/lib/search";
import styles from "./workspace.module.css";

type ListState =
  | { kind: "loading" }
  | { kind: "ready"; docs: DocumentSummary[] }
  | { kind: "login" }
  | { kind: "error"; message: string };

type Scope = "all" | "private" | "public";

/** 이 폭보다 좁으면 오른쪽 미리보기 칸이 없고, 목록을 누르면 문서 화면으로 간다(workspace.module.css와 같은 값). */
const WIDE_QUERY = "(min-width: 1100px)";

/**
 * 내 문서 작업 화면 (#25, Cobalt Archive 시안의 세 칸 배치).
 *
 * - 왼쪽: 공개 범위(전체·비공개·공개, 개수), 유형, Tag 모아보기
 * - 가운데: 검색창과 목록 (보관 제외, 고친 시각 순)
 * - 오른쪽: 고른 문서 미리보기와 동작 버튼({@link DocumentPanel})
 * 검색어·Tag는 서버가 거른다(SRCH-01~03, TKIK001-D025). 공개 범위·유형은 받아 온 목록 안에서 화면이 거른다(새 API 없음).
 * 로그인하지 않았으면 로그인 안내만 보인다. 무엇을 보여 줄지는 Spring Boot가 정한다.
 */
/**
 * 거르기에 보일 유형: 사용 중 유형과, 사용 중지라도 문서가 있는 유형 (TKIK001-D033 검토 R-7).
 * 목록에 없는 코드의 문서가 있으면 코드 그대로 더한다.
 *
 * @param types 유형 목록 (받기 전이면 null)
 * @param docs  받아 온 내 문서
 * @returns 거르기 버튼으로 보일 유형
 */
function filterTypes(
  types: readonly DocumentTypeDef[] | null,
  docs: readonly { type: string }[],
): { code: string; displayName: string }[] {
  const used = new Set(docs.map((d) => d.type));
  const out: { code: string; displayName: string }[] = (types ?? []).filter((t) => t.useYn === "Y" || used.has(t.code));
  for (const code of used) {
    if (!out.some((t) => t.code === code)) out.push({ code, displayName: code });
  }
  return out;
}

export default function DocumentsPage() {
  const router = useRouter();
  const [state, setState] = useState<ListState>({ kind: "loading" });
  const [tags, setTags] = useState<TagCount[]>([]);
  const [tag, setTag] = useState<string | null>(null);
  const [input, setInput] = useState("");
  const [q, setQ] = useState("");
  const [warning, setWarning] = useState<string | null>(null);
  const [scope, setScope] = useState<Scope>("all");
  const [type, setType] = useState<DocumentType | null>(null);
  const [selected, setSelected] = useState<string | null>(null);
  const [detail, setDetail] = useState<DocumentView | null>(null);
  const [detailError, setDetailError] = useState<string | null>(null);
  // 로그인해서 목록을 받은 뒤에만 유형 목록을 받는다(비로그인이면 401이므로).
  const types = useDocumentTypes(state.kind === "ready");

  const load = useCallback((filter: { tag: string | null; q: string }) => {
    listDocuments({ tag: filter.tag ?? undefined, q: filter.q || undefined })
      .then((docs) => setState({ kind: "ready", docs }))
      .catch((err: unknown) => {
        if (err instanceof ApiError && err.status === 401) setState({ kind: "login" });
        else if (err instanceof ApiError && err.status === 400) setWarning(SEARCH_REJECTED);
        else setState({ kind: "error", message: err instanceof Error ? err.message : String(err) });
      });
  }, []);

  const loadTags = useCallback(() => {
    listOwnerTags()
      .then(setTags)
      .catch(() => setTags([]));
  }, []);

  useEffect(() => {
    load({ tag, q });
  }, [load, tag, q]);

  useEffect(loadTags, [loadTags]);

  const docs = state.kind === "ready" ? state.docs : [];
  const shown = docs.filter((d) => (scope === "all" || d.scope === scope) && (!type || d.type === type));
  // 고른 문서가 목록에 없으면(거르기로 빠졌거나 처음) 첫 문서를 미리 본다.
  const current = shown.find((d) => d.uuid === selected) ?? shown[0] ?? null;

  useEffect(() => {
    if (!current || !window.matchMedia(WIDE_QUERY).matches) return;
    let cancelled = false;
    getDocument(current.uuid)
      .then((d) => {
        if (!cancelled) {
          setDetail(d);
          setDetailError(null);
        }
      })
      .catch((err: unknown) => {
        if (!cancelled) setDetailError(err instanceof Error ? err.message : String(err));
      });
    return () => {
      cancelled = true;
    };
    // 버전이 바뀌면(저장·공개) 다시 읽는다.
  }, [current?.uuid, current?.version]); // eslint-disable-line react-hooks/exhaustive-deps

  const pick = (uuid: string) => {
    if (window.matchMedia(WIDE_QUERY).matches) setSelected(uuid);
    else router.push(`/documents/${uuid}`);
  };

  const submit = () => {
    const w = searchWarning(input);
    setWarning(w);
    if (!w) setQ(input.trim());
  };

  const reset = () => {
    setInput("");
    setQ("");
    setTag(null);
    setScope("all");
    setType(null);
    setWarning(null);
  };

  if (state.kind === "login")
    return (
      <main>
        <LoginRequired />
      </main>
    );

  const count = (s: Scope) => (s === "all" ? docs.length : docs.filter((d) => d.scope === s).length);
  const filtered = Boolean(q || tag || type || scope !== "all");
  const shownDetail = detail && current && detail.uuid === current.uuid ? detail : null;

  return (
    <main className={styles.workspace}>
      {/* 왼쪽: 거르기 */}
      <aside className={styles.filters}>
        <section>
          <h2 className={styles.railTitle}>공개 범위</h2>
          <div role="group" aria-label="공개 범위" className={styles.scopeGroup}>
            {(
              [
                ["all", "전체 문서", "folder"],
                ["private", "비공개", "lock"],
                ["public", "공개", "globe"],
              ] as const
            ).map(([value, label, icon]) => (
              <button
                key={value}
                type="button"
                className={styles.scopeButton}
                aria-pressed={scope === value}
                onClick={() => setScope(value)}
              >
                <span className={styles.scopeLabel}>
                  <Icon name={icon} />
                  {label}
                </span>
                <span className={styles.count}>{count(value)}</span>
              </button>
            ))}
          </div>
        </section>
        <section>
          <h2 className={styles.railTitle}>문서 유형</h2>
          <div role="group" aria-label="문서 유형" className={styles.chips}>
            <button type="button" className={styles.chip} aria-pressed={type === null} onClick={() => setType(null)}>
              전체
            </button>
            {filterTypes(types, state.kind === "ready" ? state.docs : []).map((t) => (
              <button
                key={t.code}
                type="button"
                className={styles.chip}
                aria-pressed={type === t.code}
                onClick={() => setType(type === t.code ? null : t.code)}
              >
                {t.displayName}
              </button>
            ))}
          </div>
        </section>
        <section>
          <h2 className={styles.railTitle}>Tag 모아보기</h2>
          {tags.length === 0 ? (
            <p className={styles.railNote}>아직 Tag가 없습니다.</p>
          ) : (
            <TagCloud tags={tags} selected={tag} onSelect={setTag} />
          )}
        </section>
        <p className={styles.railFoot}>외부 AI 자동 전송 없음 · 파일 원본 우선 저장</p>
      </aside>

      {/* 가운데: 검색과 목록 */}
      <section className={styles.listPane} aria-label="문서 목록">
        <form
          className={styles.search}
          role="search"
          onSubmit={(e) => {
            e.preventDefault();
            submit();
          }}
        >
          <label className={styles.searchBox}>
            <Icon name="search" />
            <input
              type="search"
              value={input}
              maxLength={100}
              placeholder="제목, 요약, Tag 검색 (본문 제외)"
              aria-label="검색어"
              onChange={(e) => setInput(e.target.value)}
            />
          </label>
        </form>
        <div className={styles.listMeta}>
          <span>표시 중 {shown.length}건</span>
          {filtered && (
            <button type="button" className={styles.linkButton} onClick={reset}>
              조건 지우기
            </button>
          )}
        </div>
        <p className={styles.hint}>{SEARCH_HINT}</p>
        {warning && <Flash tone="warning">{warning}</Flash>}
        {state.kind === "loading" && <Loading />}
        {state.kind === "error" && <Flash tone="error">목록을 불러오지 못했습니다: {state.message}</Flash>}
        {state.kind === "ready" && shown.length === 0 && (
          <EmptyState icon={filtered ? "search" : "pencil"} title={filtered ? "찾는 문서가 없습니다" : "아직 문서가 없습니다"}>
            {filtered ? "검색어나 거르기 조건을 바꿔 보세요." : "오른쪽 위 \"새 문서 작성\"으로 첫 문서를 만들어 보세요."}
          </EmptyState>
        )}
        <ul className={styles.list}>
          {shown.map((d) => (
            <li key={d.uuid}>
              <button
                type="button"
                className={styles.item}
                aria-current={current?.uuid === d.uuid ? "true" : undefined}
                onClick={() => pick(d.uuid)}
              >
                <span className={styles.itemTop}>
                  <span className={`${styles.itemType} ${typeClass(styles, d.type)}`}>{typeName(types, d.type)}</span>
                  <ScopeBadge scope={d.scope} />
                </span>
                <span className={styles.itemTitle}>{d.title}</span>
                {d.summary && <span className={styles.itemSummary}>{d.summary}</span>}
                <span className={styles.itemBottom}>
                  <TagChips tags={d.tags} />
                  <Time iso={d.updatedAt} mode="relative" />
                </span>
              </button>
            </li>
          ))}
        </ul>
      </section>

      {/* 오른쪽: 미리보기 (넓은 화면만) */}
      <section className={styles.detailPane} aria-label="문서 미리보기">
        {detailError && <Flash tone="error">문서를 불러오지 못했습니다: {detailError}</Flash>}
        {!current && state.kind === "ready" && (
          <EmptyState icon="doc" title="고른 문서가 없습니다">
            가운데 목록에서 문서를 고르면 여기에 보입니다.
          </EmptyState>
        )}
        {current && !shownDetail && !detailError && <Loading />}
        {shownDetail && (
          <DocumentPanel
            compact
            doc={shownDetail}
            onChange={(next) => {
              setDetail(next);
              load({ tag, q });
            }}
            onArchived={() => {
              setSelected(null);
              setDetail(null);
              load({ tag, q });
              loadTags();
            }}
          />
        )}
      </section>
    </main>
  );
}
