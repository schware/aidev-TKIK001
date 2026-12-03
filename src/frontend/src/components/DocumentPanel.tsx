"use client";

import Link from "next/link";
import { useState } from "react";
import {
  ApiError,
  archiveDocument,
  publishDocument,
  unpublishDocument,
  type DocumentView,
} from "@/lib/api";
import { apiErrorMessage, PUBLISH_CONFIRM, typeName } from "@/lib/documents";
import { useDocumentTypes } from "@/lib/document-types";
import { Markdown } from "./Markdown";
import { ConfirmDialog } from "./ui/ConfirmDialog";
import { Icon } from "./ui/Icon";
import { btn, Flash, ScopeBadge, TagChips, TypeBadge } from "./ui/parts";
import { Time } from "./ui/Time";
import styles from "./document-panel.module.css";

type Pending = "publish" | "unpublish" | "archive" | null;

/** 확인 창 문구 (STO-03: 공개는 확인을 거친 뒤에만) */
const CONFIRM: Record<Exclude<Pending, null>, { title: string; message: string; label: string; danger?: boolean }> = {
  publish: { title: "문서를 공개할까요?", message: PUBLISH_CONFIRM, label: "문서 공개하기" },
  unpublish: {
    title: "공개를 해제할까요?",
    message: "공개 주소는 바로 열리지 않게 됩니다(비로그인 방문자에게는 404).",
    label: "공개 해제",
  },
  archive: {
    title: "문서를 보관할까요?",
    message: "목록과 공개 주소에서 사라집니다. 보관한 문서는 서버의 .archive 폴더에 남습니다.",
    label: "보관하기",
    danger: true,
  },
};

/**
 * 문서 하나를 보여 준다 (#25, Cobalt Archive 시안의 오른쪽 칸). 작업 화면의 미리보기와 문서 화면이 같이 쓴다.
 *
 * - 위: 유형·공개 범위·고친 시각, 제목, 요약, 동작 버튼(편집하기, 공개/공개 해제, 보관)
 * - 가운데 띠: UUID, 공개 주소, Tag
 * - 아래: 본문. 공개 화면과 같은 {@link Markdown} 컴포넌트로 그린다(TKIK001-D021).
 * - 공개·공개 해제·보관은 확인 창을 거친 뒤에만 API를 부른다(STO-03). 서버도 공개에 `confirm: true`를 요구한다.
 * - 버전 충돌(409)이면 새로고침하라고 안내한다.
 *
 * @param props.doc        보여 줄 문서
 * @param props.onChange   공개·공개 해제 뒤 바뀐 문서
 * @param props.onArchived 보관 뒤
 * @param props.compact    작업 화면의 오른쪽 칸이면 true (제목 크기·여백을 줄인다)
 */
export function DocumentPanel(props: {
  doc: DocumentView;
  onChange: (doc: DocumentView) => void;
  onArchived: () => void;
  compact?: boolean;
}) {
  const doc = props.doc;
  const types = useDocumentTypes();
  const [pending, setPending] = useState<Pending>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const run = async (action: Exclude<Pending, null>) => {
    setPending(null);
    setBusy(true);
    setError(null);
    try {
      if (action === "archive") {
        await archiveDocument(doc.uuid);
        props.onArchived();
      } else {
        const next =
          action === "publish" ? await publishDocument(doc.uuid, doc.version) : await unpublishDocument(doc.uuid, doc.version);
        props.onChange(next);
      }
    } catch (err) {
      setError(
        err instanceof ApiError && err.status === 409
          ? "다른 곳에서 문서가 먼저 바뀌었습니다. 새로고침한 뒤 다시 해 주세요."
          : apiErrorMessage(err),
      );
    } finally {
      setBusy(false);
    }
  };

  const confirm = pending ? CONFIRM[pending] : null;

  return (
    <article className={`${styles.panel} ${props.compact ? styles.compact : ""}`}>
      <header className={styles.head}>
        <div className={styles.headMain}>
          <div className={styles.badges}>
            <TypeBadge type={doc.type} label={typeName(types, doc.type)} />
            <ScopeBadge scope={doc.scope} />
            <span className={styles.updated}>
              <Time iso={doc.updatedAt} mode="exact" /> 수정
            </span>
          </div>
          <h1 className={styles.title}>{doc.title}</h1>
          {doc.summary && <p className={styles.summary}>{doc.summary}</p>}
        </div>
        <div className={styles.actions}>
          <Link href={`/documents/${doc.uuid}/edit`} className={btn.primary}>
            <Icon name="pencil" />
            편집하기
          </Link>
          {doc.scope === "private" ? (
            <button type="button" className={btn.base} disabled={busy} onClick={() => setPending("publish")}>
              <Icon name="globe" />
              공개하기
            </button>
          ) : (
            <button type="button" className={btn.base} disabled={busy} onClick={() => setPending("unpublish")}>
              <Icon name="lock" />
              공개 해제
            </button>
          )}
          <button type="button" className={btn.danger} disabled={busy} onClick={() => setPending("archive")}>
            <Icon name="archive" />
            보관
          </button>
        </div>
      </header>

      <dl className={styles.strip}>
        <div>
          <dt>UUID</dt>
          <dd className={styles.mono}>{doc.uuid}</dd>
        </div>
        <div>
          <dt>공개 URL (/p/slug-id)</dt>
          <dd className={styles.mono}>
            {doc.publicPath ? <a href={doc.publicPath}>{doc.publicPath}</a> : <span className={styles.none}>비공개 문서</span>}
          </dd>
        </div>
        <div>
          <dt>Tag</dt>
          <dd>{doc.tags.length > 0 ? <TagChips tags={doc.tags} /> : <span className={styles.none}>없음</span>}</dd>
        </div>
        <div>
          <dt>만든 시각</dt>
          <dd>
            <Time iso={doc.createdAt} mode="exact" />
          </dd>
        </div>
      </dl>

      {error && <Flash tone="error">{error}</Flash>}

      <div className={styles.body}>
        <Markdown source={doc.body} />
      </div>

      <ConfirmDialog
        open={confirm !== null}
        title={confirm?.title ?? ""}
        message={confirm?.message ?? ""}
        confirmLabel={confirm?.label ?? ""}
        danger={confirm?.danger}
        onClose={() => setPending(null)}
        onConfirm={() => pending && void run(pending)}
      />
    </article>
  );
}
