"use client";

import { useState } from "react";
import {
  ApiError,
  createDocument,
  sqlTables,
  updateDocument,
  type DocumentInput,
  type DocumentType,
  type DocumentView,
} from "@/lib/api";
import {
  addTag,
  BODY_TEMPLATES,
  extractSqlBlocks,
  tagLimitMessage,
  TYPE_LABELS,
} from "@/lib/documents";
import { Markdown } from "./Markdown";
import styles from "./document-form.module.css";

type Status =
  | { kind: "idle" }
  | { kind: "saving" }
  | { kind: "error"; message: string }
  | { kind: "conflict"; currentVersion: number | null };

/**
 * 문서 입력 폼 (TKIK001-D017: 유형별 폼, 서버가 Front Matter를 만든다).
 *
 * - 유형을 고르면 본문이 비어 있거나 이전 유형의 틀 그대로일 때 새 유형의 틀을 넣는다.
 * - 쿼리 문서는 본문의 ```` ```sql ```` 블록에서 테이블 이름 후보를 찾아 보여 준다. 사용자가 골라 Tag에 넣는다(D017 답 1).
 * - Tag가 6개를 넘으면 저장 버튼을 막고 지우도록 안내한다(서버도 거부한다).
 * - 미리보기는 공개 화면과 같은 {@link Markdown} 컴포넌트로 그린다(TKIK001-D021).
 * - 버전 충돌(409)이면 다시 불러오도록 안내한다(STO-07).
 *
 * @param props.initial 수정할 문서. 새 문서면 null
 * @param props.onSaved 저장 성공 후 부른다
 */
export function DocumentForm(props: { initial: DocumentView | null; onSaved: (doc: DocumentView) => void }) {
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

  const tagMessage = tagLimitMessage(tags);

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

  const save = async () => {
    const input: DocumentInput = { title, type, summary, tags, body, version: init?.version };
    setStatus({ kind: "saving" });
    try {
      const saved = init ? await updateDocument(init.uuid, input) : await createDocument(input);
      setStatus({ kind: "idle" });
      props.onSaved(saved);
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) {
        setStatus({ kind: "conflict", currentVersion: err.currentVersion });
      } else {
        setStatus({ kind: "error", message: err instanceof Error ? err.message : String(err) });
      }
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
      <label className={styles.field}>
        유형
        <select value={type} onChange={(e) => changeType(e.target.value as DocumentType)}>
          {(Object.keys(TYPE_LABELS) as DocumentType[]).map((t) => (
            <option key={t} value={t}>
              {TYPE_LABELS[t]}
            </option>
          ))}
        </select>
      </label>

      <label className={styles.field}>
        제목
        <input value={title} maxLength={200} required onChange={(e) => setTitle(e.target.value)} />
      </label>

      <label className={styles.field}>
        요약
        <textarea value={summary} maxLength={1000} rows={2} onChange={(e) => setSummary(e.target.value)} />
      </label>

      <div className={styles.field}>
        Tag
        <div className={styles.tags}>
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
            placeholder="Tag 입력 후 Enter"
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
        {tagMessage && <p role="alert">{tagMessage}</p>}
      </div>

      {type === "query" && (
        <div className={styles.field}>
          <button type="button" onClick={() => void findTables()}>
            쿼리에서 테이블 이름 찾기
          </button>
          {candidateNote && <p className={styles.note}>{candidateNote}</p>}
          {candidates && candidates.length > 0 && (
            <div className={styles.tags}>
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

      <div className={styles.field}>
        <div className={styles.tabs}>
          <button type="button" aria-pressed={!preview} onClick={() => setPreview(false)}>
            쓰기
          </button>
          <button type="button" aria-pressed={preview} onClick={() => setPreview(true)}>
            미리보기
          </button>
        </div>
        {preview ? (
          <div className={styles.preview}>
            <Markdown source={body} />
          </div>
        ) : (
          <textarea
            className={styles.body}
            value={body}
            rows={20}
            spellCheck={false}
            onChange={(e) => setBody(e.target.value)}
          />
        )}
      </div>

      {status.kind === "error" && <p role="alert">저장하지 못했습니다: {status.message}</p>}
      {status.kind === "conflict" && (
        <p role="alert">
          다른 곳에서 이 문서가 먼저 바뀌었습니다(지금 버전 {status.currentVersion ?? "?"}). 내 변경을 복사해 두고{" "}
          <button type="button" onClick={() => window.location.reload()}>
            다시 불러오기
          </button>
        </p>
      )}

      <div>
        <button type="submit" disabled={status.kind === "saving" || tagMessage !== null || !title.trim()}>
          {status.kind === "saving" ? "저장 중…" : "저장"}
        </button>
      </div>
    </form>
  );
}
