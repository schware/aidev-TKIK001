"use client";

import Link from "next/link";
import { useRef, useState, useSyncExternalStore } from "react";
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
  defaultTypeCode,
  extractSqlBlocks,
  MAX_TAGS,
  PUBLISH_CONFIRM,
  QUERY_TYPE,
  selectableTypes,
  tagLimitMessage,
  templateOf,
} from "@/lib/documents";
import { useDocumentTypes } from "@/lib/document-types";
import { clearDraft, draftKey, parseDraft, saveDraft } from "@/lib/draft";
import { IMPORT_ACCEPT, ImportError, importFile, readFileBytes, type Imported } from "@/lib/import";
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

/** sessionStorage는 다른 탭의 변경만 알리므로 구독하지 않는다(보관·삭제는 이 폼이 직접 하고 상태로 다시 그린다). */
const noSubscribe = () => () => {};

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
 * - 유형 목록·본문 틀은 DB 공통코드에서 받는다(TKIK001-D033). 사용 중지 유형은 고를 수 없지만, 고치는 문서의
 *   지금 유형이면 남긴다(R-4). 새 문서의 기본 유형은 사용 중 유형 중 가장 앞이다(R-3).
 * - 유형을 고르면 본문이 비어 있거나 이전 유형의 틀 그대로일 때 새 유형의 틀을 넣는다.
 * - 쿼리 문서는 본문의 ```` ```sql ```` 블록에서 테이블 이름 후보를 찾아 보여 준다. 사용자가 골라 Tag에 넣는다(D017 답 1).
 * - Tag가 6개를 넘으면 저장 버튼을 막고 지우도록 안내한다(서버도 거부한다).
 * - 미리보기는 공개 화면과 같은 {@link Markdown} 컴포넌트로 그린다(TKIK001-D021).
 * - 공개는 저장하지 않은 변경이 없을 때만, 확인 창을 거친 뒤 한다(STO-03).
 * - 버전 충돌(409)이면 다시 불러오도록 안내한다(STO-07).
 * - 로그인이 끝나 저장이 401이면 입력을 이 탭(sessionStorage)에 보관한다. 다시 로그인해 같은 화면에 오면
 *   "저장하지 못한 내용이 있습니다"로 불러오거나 버린다. 저장에 성공하면 지운다(#38, `src/lib/draft.ts`).
 * - [md 파일 불러오기]: .md·.sql·.txt 내용을 브라우저가 읽어 본문에 넣는다(#31, `src/lib/import.ts`). 파일은 서버로 가지 않는다.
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
  const types = useDocumentTypes();
  // 새 문서는 유형 목록을 받은 뒤 기본 유형을 정한다(아래 effect). 그 전에는 빈 값이고 저장할 수 없다.
  const [type, setType] = useState<DocumentType>(init?.type ?? "");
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
  // md 파일 불러오기 (#31): 덮어쓰기 확인을 기다리는 결과, 안내·오류 문장
  const [pendingImport, setPendingImport] = useState<Imported | null>(null);
  const [importNote, setImportNote] = useState<string | null>(null);
  const [importError, setImportError] = useState<string | null>(null);
  const fileInput = useRef<HTMLInputElement>(null);
  // 저장하지 못하고 보관한 입력 (#38). 서버에서 그릴 때는 없음. 불러오거나 버리거나 방금 보관했으면 숨긴다.
  const draftUuid = init?.uuid ?? null;
  const draftRaw = useSyncExternalStore(
    noSubscribe,
    () => sessionStorage.getItem(draftKey(draftUuid)),
    () => null,
  );
  const [draftDone, setDraftDone] = useState(false);
  const draft = draftDone ? null : parseDraft(draftRaw);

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
  const canSave =
    status.kind !== "saving" && tagMessage === null && title.trim() !== "" && !tooBig && type !== "";
  const options = types ? selectableTypes(types, init?.type) : [];
  const queryUsable = types?.some((t) => t.code === QUERY_TYPE && t.useYn === "Y") ?? false;
  const isTemplate = (text: string) => text.trim() === "" || text === templateOf(types, type);

  // 새 문서: 유형 목록이 오면 한 번만 기본 유형과 그 본문 틀을 넣는다(렌더 중 상태 맞추기, effect 없이).
  const [seeded, setSeeded] = useState(init !== null);
  if (!seeded && types) {
    const first = defaultTypeCode(types);
    setSeeded(true);
    setType(first);
    if (body.trim() === "") setBody(templateOf(types, first));
  }

  const changeType = (next: DocumentType) => {
    if (isTemplate(body)) {
      setBody(templateOf(types, next));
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
    if (err instanceof ApiError && err.status === 401) {
      // 로그인이 끝났다. 쓰던 내용을 이 탭에 보관한다(#38). 내용은 log에 남기지 않는다.
      const kept = saveDraft(draftUuid, { title, type, summary, tags, body });
      // 방금 보관한 것을 같은 화면에서 "불러올까요?"로 묻지 않는다. 다시 로그인해 이 화면이 새로 열릴 때 묻는다.
      setDraftDone(true);
      setStatus({
        kind: "error",
        message: kept
          ? "로그인이 끝났습니다. 쓰던 내용은 이 탭에 보관했습니다. 다시 로그인하면 이 화면에서 불러올 수 있습니다."
          : "로그인이 끝났습니다. 쓰던 내용을 보관하지 못했습니다(브라우저 저장 공간 부족). 다시 로그인하기 전에 본문을 복사해 두세요.",
      });
    } else if (err instanceof ApiError && err.status === 409) {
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
      clearDraft(draftUuid);
      setDraftDone(true);
      setStatus({ kind: "idle" });
      props.onSaved(saved);
    } catch (err) {
      fail(err);
    }
  };

  /**
   * 불러온 내용을 폼에 넣는다 (#31). 새 문서에서 sql 파일이면 유형을 query로 바꾸고,
   * 편집 화면에서는 유형을 바꾸지 않는다(이미 있는 문서의 유형이 저절로 바뀌지 않게, Sun&Moon 2026-12-03).
   * 제목 칸이 비어 있을 때만 `# 제목`으로 채운다. 저장은 사람이 [저장하기]를 눌러야 한다.
   */
  const applyImport = (imported: Imported) => {
    setPendingImport(null);
    setBody(imported.body);
    // query 유형이 사용 중일 때만 바꾼다(TKIK001-D033 결론 4).
    if (!init && imported.kind === "sql" && queryUsable) setType(QUERY_TYPE);
    if (!title.trim() && imported.title) setTitle(imported.title);
    setCandidates(null);
    const notes = [
      imported.frontMatterRemoved ? "맨 위 Front Matter는 떼었습니다(서버가 만듭니다)." : null,
      imported.cp949 ? "CP949(EUC-KR) 파일로 읽었습니다." : null,
      imported.kind === "sql" ? "쿼리를 Query 틀에 넣었습니다. Summary를 채워 주세요." : null,
    ].filter(Boolean);
    setImportNote(`파일을 불러왔습니다. 저장해야 문서가 됩니다. ${notes.join(" ")}`.trim());
  };

  const onFile = async (file: File | undefined) => {
    setImportError(null);
    setImportNote(null);
    if (!file) return;
    try {
      const queryTemplate = types?.find((t) => t.code === QUERY_TYPE)?.bodyTemplate;
      const imported = importFile(file.name, await readFileBytes(file), queryTemplate);
      // 본문이 비어 있거나 유형 틀 그대로면 바로 넣고, 아니면 덮어쓸지 묻는다.
      if (isTemplate(body)) applyImport(imported);
      else setPendingImport(imported);
    } catch (err) {
      setImportError(err instanceof ImportError ? err.message : `파일을 읽지 못했습니다: ${String(err)}`);
    } finally {
      // 같은 파일을 다시 골라도 change가 일어나게 비운다.
      if (fileInput.current) fileInput.current.value = "";
    }
  };

  /** 보관한 입력을 폼에 넣는다. 저장은 사람이 [저장하기]를 눌러야 한다. */
  const restoreDraft = () => {
    if (!draft) return;
    setTitle(draft.title);
    setType(draft.type);
    setSummary(draft.summary);
    setTags(draft.tags);
    setBody(draft.body);
    setCandidates(null);
    clearDraft(draftUuid);
    setDraftDone(true);
    setStatus({ kind: "idle" });
    setImportNote("보관한 내용을 불러왔습니다. 저장해야 반영됩니다.");
  };

  const discardDraft = () => {
    clearDraft(draftUuid);
    setDraftDone(true);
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
          <input
            ref={fileInput}
            type="file"
            accept={IMPORT_ACCEPT}
            className="visually-hidden"
            aria-label="불러올 파일"
            data-testid="import-file"
            onChange={(e) => void onFile(e.target.files?.[0])}
          />
          <button
            type="button"
            className={btn.base}
            title=".md, .sql, .txt 파일 내용을 본문으로 불러옵니다. 파일은 서버로 보내지 않습니다."
            onClick={() => fileInput.current?.click()}
          >
            <Icon name="doc" />
            md 파일 불러오기
          </button>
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

      {draft && (
        <Flash tone="warning">
          <p>
            저장하지 못한 내용이 있습니다({new Date(draft.savedAt).toLocaleString("ko-KR")} 보관). 불러올까요?{" "}
            <button type="button" className={`${btn.primary} ${btn.small}`} onClick={restoreDraft}>
              불러오기
            </button>{" "}
            <button type="button" className={btn.small} onClick={discardDraft}>
              버리기
            </button>
          </p>
        </Flash>
      )}
      {importError && <Flash tone="error">{importError}</Flash>}
      {importNote && <Flash tone="info">{importNote}</Flash>}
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
          <select value={type} disabled={!types} onChange={(e) => changeType(e.target.value)}>
            {!types && <option value={type}>{type || "유형 불러오는 중…"}</option>}
            {options.map((t) => (
              <option key={t.code} value={t.code}>
                {t.displayName} ({t.code}){t.useYn === "N" ? " · 사용 중지" : ""}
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
        {type === QUERY_TYPE && (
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
        open={pendingImport !== null}
        title="본문을 파일 내용으로 바꿀까요?"
        message={"지금 본문이 파일 내용으로 바뀝니다. 저장하기 전에는 문서가 바뀌지 않고, 저장한 뒤에도 이전 내용은 변경 이력(Git)에 남습니다."}
        confirmLabel="파일 내용으로 바꾸기"
        onClose={() => setPendingImport(null)}
        onConfirm={() => pendingImport && applyImport(pendingImport)}
      />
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
