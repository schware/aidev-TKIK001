"use client";

import Link from "next/link";
import { useState } from "react";
import {
  ApiError,
  createDocument,
  publishDocument,
  sqlTables,
  updateDocument,
  type DocumentInput,
  type DocumentType,
  type DocumentView,
} from "@/lib/api";
import {
  addTag,
  apiErrorMessage,
  BODY_TEMPLATES,
  extractSqlBlocks,
  MAX_TAGS,
  PUBLISH_CONFIRM,
  tagLimitMessage,
  TYPE_LABELS,
} from "@/lib/documents";
import { expectedPublicPath } from "@/lib/slug";
import { Markdown } from "./Markdown";
import { ConfirmDialog } from "./ui/ConfirmDialog";
import { Icon } from "./ui/Icon";
import { btn, Flash, ScopeBadge } from "./ui/parts";
import styles from "./document-form.module.css";

type Status =
  | { kind: "idle" }
  | { kind: "saving" }
  | { kind: "error"; message: string }
  | { kind: "conflict"; currentVersion: number | null };

/** 문서 파일 상한 (DOC-06). 서버도 같은 기준으로 거부한다. */
const MAX_FILE_BYTES = 1024 * 1024;

/**
 * 본문 크기를 "12.4 KiB"처럼 보인다. 파일에는 Front Matter도 들어가므로 실제 파일은 조금 더 크다.
 *
 * @param bytes 바이트 수
 * @returns 화면 글자
 */
export function formatSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  return `${(bytes / 1024).toFixed(1)} KiB`;
}

/**
 * 문서 입력 화면 (TKIK001-D017: 유형별 폼, 서버가 Front Matter를 만든다). 모양은 Cobalt Archive 시안(#25)을 따른다.
 *
 * - 위 막대: 돌아가기, 공개 범위, 본문 크기(1 MiB 상한), [저장하기], 저장된 문서면 [문서 공개하기]
 * - Front Matter 띠: 유형, 제목, Tag(최대 6개), 요약
 * - 본문: 넓은 화면은 Markdown 원문과 미리보기를 좌우로, 좁은 화면은 쓰기·미리보기 탭
 * - 유형을 고르면 본문이 비어 있거나 이전 유형의 틀 그대로일 때 새 유형의 틀을 넣는다.
 * - 쿼리 문서는 본문의 ```` ```sql ```` 블록에서 테이블 이름 후보를 찾아 보여 준다. 사용자가 골라 Tag에 넣는다(D017 답 1).
 * - Tag가 6개를 넘으면 저장 버튼을 막고 지우도록 안내한다(서버도 거부한다).
 * - 미리보기는 공개 화면과 같은 {@link Markdown} 컴포넌트로 그린다(TKIK001-D021).
 * - 공개는 저장하지 않은 변경이 없을 때만, 확인 창을 거친 뒤 한다(STO-03).
 * - 버전 충돌(409)이면 다시 불러오도록 안내한다(STO-07).
 *
 * @param props.initial    수정할 문서. 새 문서면 null
 * @param props.onSaved    저장·공개 성공 후 부른다
 * @param props.cancelHref 돌아가기·취소가 갈 주소
 */
export function DocumentForm(props: {
  initial: DocumentView | null;
  onSaved: (doc: DocumentView) => void;
  cancelHref: string;
}) {
  const init = props.initial;
  const [type, setType] = useState<DocumentType>(init?.type ?? "thought");
  const [title, setTitle] = useState(init?.title ?? "");
  const [summary, setSummary] = useState(init?.summary ?? "");
  const [tags, setTags] = useState<string[]>(init?.tags ?? []);
  const [tagInput, setTagInput] = useState("");
  const [body, setBody] = useState(init?.body ?? "");
  const [preview, setPreview] = useState(false);
  const [candidates, setCandidates] = useState<string[] | null>(null);
  const [candidateNote, setCandidateNote] = useState<string | null>(null);
  const [status, setStatus] = useState<Status>({ kind: "idle" });
  const [confirmPublish, setConfirmPublish] = useState(false);

  const tagMessage = tagLimitMessage(tags);
  const bytes = new TextEncoder().encode(body).length;
  const tooBig = bytes > MAX_FILE_BYTES;
  const dirty =
    !init ||
    init.type !== type ||
    init.title !== title ||
    (init.summary ?? "") !== summary ||
    init.body !== body ||
    init.tags.join("\n") !== tags.join("\n");
  const canSave = status.kind !== "saving" && tagMessage === null && title.trim() !== "" && !tooBig;

  const changeType = (next: DocumentType) => {
    if (body.trim() === "" || body === BODY_TEMPLATES[type]) {
      setBody(BODY_TEMPLATES[next]);
    }
    setType(next);
    setCandidates(null);
  };

  const findTables = async () => {
    const sql = extractSqlBlocks(body);
    if (!sql) {
      setCandidates([]);
      setCandidateNote("본문에 ```sql 블록이 없습니다.");
      return;
    }
    try {
      const res = await sqlTables(sql);
      setCandidates(res.tables);
      setCandidateNote(res.parsed ? null : "쿼리를 해석하지 못했습니다. Tag를 직접 넣어 주세요.");
    } catch (err) {
      setCandidateNote(err instanceof Error ? err.message : String(err));
    }
  };

  const fail = (err: unknown) => {
    if (err instanceof ApiError && err.status === 409) {
      setStatus({ kind: "conflict", currentVersion: err.currentVersion });
    } else {
      setStatus({ kind: "error", message: apiErrorMessage(err) });
    }
  };

  const save = async () => {
    const input: DocumentInput = { title, type, summary, tags, body, version: init?.version };
    setStatus({ kind: "saving" });
    try {
      const saved = init ? await updateDocument(init.uuid, input) : await createDocument(input);
      setStatus({ kind: "idle" });
      props.onSaved(saved);
    } catch (err) {
      fail(err);
    }
  };

  const publish = async () => {
    if (!init) return;
    setConfirmPublish(false);
    setStatus({ kind: "saving" });
    try {
      const doc = await publishDocument(init.uuid, init.version);
      setStatus({ kind: "idle" });
      props.onSaved(doc);
    } catch (err) {
      fail(err);
    }
  };

  return (
    <form
      className={styles.form}
      onSubmit={(e) => {
        e.preventDefault();
        void save();
      }}
    >
      {/* 위 막대: 돌아가기, 공개 범위, 크기, 저장·공개 */}
      <div className={styles.taskBar}>
        <Link href={props.cancelHref} className={styles.back}>
          <Icon name="arrowLeft" />
          {init ? "문서로" : "내 문서"}
        </Link>
        <span className={styles.divider} aria-hidden="true" />
        <ScopeBadge scope={init?.scope ?? "private"} />
        {!init && <span className={styles.note}>새 문서는 비공개로 만들어집니다</span>}
        <span className={`${styles.size} ${tooBig ? styles.tooBig : ""}`} title="본문 크기 / 문서 파일 상한">
          {formatSize(bytes)} / 1 MiB
        </span>
        <div className={styles.taskActions}>
          <button type="submit" className={btn.primary} disabled={!canSave}>
            <Icon name="save" />
            {status.kind === "saving" ? "저장 중…" : "저장하기"}
          </button>
          {init && init.scope === "private" && (
            <button
              type="button"
              className={btn.base}
              disabled={dirty || status.kind === "saving"}
              title={dirty ? "저장한 뒤 공개할 수 있습니다" : undefined}
              onClick={() => setConfirmPublish(true)}
            >
              <Icon name="globe" />
              문서 공개하기
            </button>
          )}
        </div>
      </div>

      {status.kind === "error" && <Flash tone="error">저장하지 못했습니다: {status.message}</Flash>}
      {status.kind === "conflict" && (
        <Flash tone="error">
          <p>
            다른 곳에서 이 문서가 먼저 바뀌었습니다(지금 버전 {status.currentVersion ?? "?"}). 내 변경을 복사해 두고{" "}
            <button type="button" className={btn.small} onClick={() => window.location.reload()}>
              다시 불러오기
            </button>
          </p>
        </Flash>
      )}
      {tooBig && <Flash tone="warning">본문이 1 MiB를 넘어 저장할 수 없습니다. 내용을 나눠 주세요(DOC-06).</Flash>}

      {/* Front Matter 띠 */}
      <section className={styles.meta} aria-label="문서 정보">
        <label className={`${styles.field} ${styles.typeField}`}>
          <span className={styles.label}>유형</span>
          <select value={type} onChange={(e) => changeType(e.target.value as DocumentType)}>
            {(Object.keys(TYPE_LABELS) as DocumentType[]).map((t) => (
              <option key={t} value={t}>
                {TYPE_LABELS[t]} ({t})
              </option>
            ))}
          </select>
        </label>
        <label className={`${styles.field} ${styles.titleField}`}>
          <span className={styles.label}>
            제목 <span className={styles.help}>(1~200자)</span>
          </span>
          <input value={title} maxLength={200} required onChange={(e) => setTitle(e.target.value)} />
          {init && (
            <span className={styles.help} title="실제 주소는 서버가 정합니다. 짧은 id가 겹치면 전체 UUID를 씁니다(D016)">
              {init.scope === "public" && init.publicPath ? "공개 주소: " : "공개하면(예상): "}
              <span className={styles.slug}>
                {init.scope === "public" && init.publicPath && title === init.title
                  ? init.publicPath
                  : expectedPublicPath(title, init.uuid)}
              </span>
            </span>
          )}
        </label>
        <div className={`${styles.field} ${styles.tagField}`}>
          <span className={styles.label}>
            Tag{" "}
            <span className={styles.help}>
              (최대 {MAX_TAGS}개 · 대소문자 보존) {tags.length} / {MAX_TAGS} 사용
            </span>
          </span>
          <div className={styles.tagInput}>
            {tags.map((t) => (
              <span key={t} className={styles.tag}>
                {t}
                <button type="button" aria-label={`${t} 지우기`} onClick={() => setTags(tags.filter((x) => x !== t))}>
                  ×
                </button>
              </span>
            ))}
            <input
              value={tagInput}
              placeholder="Tag 추가 (Enter)"
              aria-label="Tag 입력"
              onChange={(e) => setTagInput(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === "Enter") {
                  e.preventDefault();
                  setTags(addTag(tags, tagInput));
                  setTagInput("");
                }
              }}
            />
          </div>
        </div>
        <label className={`${styles.field} ${styles.summaryField}`}>
          <span className={styles.label}>
            요약 <span className={styles.help}>(목록·검색에 쓰임, 최대 1,000자)</span>
          </span>
          <textarea value={summary} maxLength={1000} rows={2} onChange={(e) => setSummary(e.target.value)} />
        </label>
        {tagMessage && (
          <div className={styles.full}>
            <Flash tone="warning">{tagMessage}</Flash>
          </div>
        )}
        {type === "query" && (
          <div className={`${styles.queryHelper} ${styles.full}`}>
            <button type="button" onClick={() => void findTables()}>
              <Icon name="query" />
              쿼리에서 테이블 이름 찾기
            </button>
            <span className={styles.help}>테이블 이름 후보: 본문의 ```sql 블록에서 찾습니다. 눌러서 Tag로 넣습니다(D020).</span>
            {candidateNote && <p className={styles.help}>{candidateNote}</p>}
            {candidates && candidates.length > 0 && (
              <div className={styles.candidates}>
                {candidates
                  .filter((c) => !tags.some((t) => t.toLowerCase() === c.toLowerCase()))
                  .map((c) => (
                    <button key={c} type="button" className={styles.candidate} onClick={() => setTags(addTag(tags, c))}>
                      + {c}
                    </button>
                  ))}
              </div>
            )}
          </div>
        )}
      </section>

      {/* 본문: 원문 | 미리보기 */}
      <div className={styles.tabs} role="tablist" aria-label="본문 보기">
        <button type="button" role="tab" aria-selected={!preview} onClick={() => setPreview(false)}>
          쓰기
        </button>
        <button type="button" role="tab" aria-selected={preview} onClick={() => setPreview(true)}>
          미리보기
        </button>
      </div>
      <div className={`${styles.split} ${preview ? styles.showPreview : styles.showSource}`}>
        <section className={`${styles.pane} ${styles.sourcePane}`}>
          <header className={styles.paneHead}>
            <span>Markdown 원문 (Front Matter는 서버가 만듦)</span>
          </header>
          <textarea
            className={styles.body}
            value={body}
            spellCheck={false}
            aria-label="본문"
            onChange={(e) => setBody(e.target.value)}
          />
        </section>
        <section className={`${styles.pane} ${styles.previewPane}`}>
          <header className={styles.paneHead}>
            <span>미리보기</span>
            <span className={styles.help}>공개 화면과 같은 정제 규칙</span>
          </header>
          <div className={styles.preview}>
            {body.trim() ? <Markdown source={body} /> : <p className={styles.help}>미리 볼 내용이 없습니다.</p>}
          </div>
        </section>
      </div>

      <ConfirmDialog
        open={confirmPublish}
        title="문서를 공개로 전환할까요?"
        message={PUBLISH_CONFIRM}
        confirmLabel="문서 공개하기"
        onClose={() => setConfirmPublish(false)}
        onConfirm={() => void publish()}
      />
    </form>
  );
}
