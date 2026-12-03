"use client";

import { useEffect, useState } from "react";
import {
  createDocumentType,
  updateDocumentType,
  type DocumentTypeDef,
  type DocumentTypeInput,
} from "@/lib/api";
import { btn, Flash, Loading } from "@/components/ui/parts";
import { apiErrorMessage } from "@/lib/documents";
import { loadDocumentTypes, reloadDocumentTypes } from "@/lib/document-types";
import styles from "./admin.module.css";

/** 코드 모양 (서버 `DocumentRules.checkTypeCode`와 같다). 화면 안내용이고 판단은 서버가 한다. */
const CODE_PATTERN = "[a-z][a-z0-9\\-]{0,29}";

type Draft = { displayName: string; bodyTemplate: string; sortOrder: string; useYn: "Y" | "N" };

const toDraft = (t: DocumentTypeDef): Draft => ({
  displayName: t.displayName,
  bodyTemplate: t.bodyTemplate,
  sortOrder: String(t.sortOrder),
  useYn: t.useYn,
});

const toInput = (d: Draft): DocumentTypeInput => ({
  displayName: d.displayName,
  bodyTemplate: d.bodyTemplate,
  sortOrder: d.sortOrder.trim() === "" ? undefined : Number(d.sortOrder),
  useYn: d.useYn,
});

/**
 * 문서 유형 관리 (TKIK001-D033). 관리 화면 아래에 붙는다.
 *
 * - 목록: 순서, 코드, 표시 이름, 사용 여부. 사용 중지 유형도 보인다.
 * - 고치기: 표시 이름·본문 틀·순서·사용 여부. 코드는 바꾸지 않는다(결론 1).
 * - 지우기는 없다. [사용 중지]·[다시 사용]으로 바꾼다(결론 2). 사용 중지 유형의 문서는 그대로 보이고 고칠 수 있다.
 * - 추가: 코드는 영문 소문자로 시작, 영문 소문자·숫자·하이픈, 30자까지.
 * - 바꾸면 이 브라우저의 유형 목록을 다시 받는다(새 문서 폼·거르기에 바로 반영).
 *
 * @param props.refreshKey 값이 바뀌면 목록을 다시 받는다(Re-index가 유형을 등록한 뒤)
 */
export function DocumentTypesAdmin(props: { refreshKey?: unknown }) {
  const [types, setTypes] = useState<DocumentTypeDef[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [note, setNote] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [editing, setEditing] = useState<string | null>(null);
  const [draft, setDraft] = useState<Draft | null>(null);
  const [adding, setAdding] = useState<Draft & { code: string }>({
    code: "",
    displayName: "",
    bodyTemplate: "",
    sortOrder: "",
    useYn: "Y",
  });

  useEffect(() => {
    const load = props.refreshKey === undefined ? loadDocumentTypes() : reloadDocumentTypes();
    load.then(setTypes).catch((err: unknown) => setError(apiErrorMessage(err)));
  }, [props.refreshKey]);

  const run = async (action: () => Promise<DocumentTypeDef>, done: string) => {
    setBusy(true);
    setError(null);
    setNote(null);
    try {
      const saved = await action();
      setTypes(await reloadDocumentTypes());
      setNote(`${saved.displayName} (${saved.code}): ${done}`);
      return true;
    } catch (err) {
      setError(apiErrorMessage(err));
      return false;
    } finally {
      setBusy(false);
    }
  };

  const save = async (code: string) => {
    if (!draft) return;
    if (await run(() => updateDocumentType(code, toInput(draft)), "저장했습니다.")) {
      setEditing(null);
      setDraft(null);
    }
  };

  const toggle = (t: DocumentTypeDef) =>
    void run(
      () => updateDocumentType(t.code, toInput({ ...toDraft(t), useYn: t.useYn === "Y" ? "N" : "Y" })),
      t.useYn === "Y" ? "사용 중지했습니다. 새 문서에서 고를 수 없습니다." : "다시 사용합니다.",
    );

  const add = async () => {
    const ok = await run(
      () => createDocumentType({ ...toInput(adding), code: adding.code.trim() }),
      "추가했습니다. 새 문서에서 고를 수 있습니다.",
    );
    if (ok) setAdding({ code: "", displayName: "", bodyTemplate: "", sortOrder: "", useYn: "Y" });
  };

  return (
    <section className={styles.report} aria-labelledby="types-title">
      <header className={styles.reportHead}>
        <h2 id="types-title">문서 유형</h2>
        <span className={styles.tag}>공통코드 · 지우지 않고 사용 중지</span>
      </header>
      <p className={styles.small}>
        코드는 md 파일의 <code>type</code> 값이라 만든 뒤 바꾸지 않습니다. 사용 중지한 유형은 새 문서에서 고를 수 없지만, 그 유형의
        문서는 그대로 보이고 고칠 수 있습니다. <code>query</code> 유형만 테이블 이름 찾기와 .sql 불러오기를 합니다(TKIK001-D033).
      </p>
      {error && <Flash tone="error">{error}</Flash>}
      {note && <Flash tone="info">{note}</Flash>}
      {!types && !error && <Loading />}
      {types && (
        <table className={styles.typeTable}>
          <thead>
            <tr>
              <th scope="col">순서</th>
              <th scope="col">코드</th>
              <th scope="col">표시 이름</th>
              <th scope="col">사용</th>
              <th scope="col">
                <span className="visually-hidden">동작</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {types.map((t) =>
              editing === t.code && draft ? (
                <tr key={t.code} className={styles.editRow}>
                  <td colSpan={5}>
                    <form
                      className={styles.typeForm}
                      onSubmit={(e) => {
                        e.preventDefault();
                        void save(t.code);
                      }}
                    >
                      <span className={styles.mono}>{t.code}</span>
                      <label>
                        표시 이름
                        <input
                          value={draft.displayName}
                          maxLength={50}
                          required
                          onChange={(e) => setDraft({ ...draft, displayName: e.target.value })}
                        />
                      </label>
                      <label>
                        순서
                        <input
                          type="number"
                          min={0}
                          max={9999}
                          required
                          value={draft.sortOrder}
                          onChange={(e) => setDraft({ ...draft, sortOrder: e.target.value })}
                        />
                      </label>
                      <label className={styles.inline}>
                        <input
                          type="checkbox"
                          checked={draft.useYn === "Y"}
                          onChange={(e) => setDraft({ ...draft, useYn: e.target.checked ? "Y" : "N" })}
                        />
                        사용
                      </label>
                      <label className={styles.wide}>
                        본문 틀 (새 문서에서 이 유형을 고르면 본문에 들어갑니다)
                        <textarea
                          rows={6}
                          value={draft.bodyTemplate}
                          onChange={(e) => setDraft({ ...draft, bodyTemplate: e.target.value })}
                        />
                      </label>
                      <div className={styles.wide}>
                        <button type="submit" className={btn.primary} disabled={busy}>
                          저장
                        </button>{" "}
                        <button
                          type="button"
                          className={btn.base}
                          onClick={() => {
                            setEditing(null);
                            setDraft(null);
                          }}
                        >
                          취소
                        </button>
                      </div>
                    </form>
                  </td>
                </tr>
              ) : (
                <tr key={t.code} className={t.useYn === "N" ? styles.off : undefined}>
                  <td className={styles.mono}>{t.sortOrder}</td>
                  <td className={styles.mono}>{t.code}</td>
                  <td>{t.displayName}</td>
                  <td>{t.useYn === "Y" ? "사용" : "사용 중지"}</td>
                  <td className={styles.actions}>
                    <button
                      type="button"
                      className={btn.small}
                      disabled={busy || editing !== null}
                      onClick={() => {
                        setEditing(t.code);
                        setDraft(toDraft(t));
                      }}
                    >
                      고치기
                    </button>{" "}
                    <button type="button" className={btn.small} disabled={busy || editing !== null} onClick={() => toggle(t)}>
                      {t.useYn === "Y" ? "사용 중지" : "다시 사용"}
                    </button>
                  </td>
                </tr>
              ),
            )}
          </tbody>
        </table>
      )}

      <form
        className={styles.typeForm}
        aria-label="유형 추가"
        onSubmit={(e) => {
          e.preventDefault();
          void add();
        }}
      >
        <h3 className={styles.wide}>유형 추가</h3>
        <label>
          코드
          <input
            value={adding.code}
            required
            maxLength={30}
            pattern={CODE_PATTERN}
            placeholder="meeting-note"
            title="영문 소문자로 시작, 영문 소문자·숫자·하이픈, 30자까지. 만든 뒤 바꿀 수 없습니다."
            onChange={(e) => setAdding({ ...adding, code: e.target.value })}
          />
        </label>
        <label>
          표시 이름
          <input
            value={adding.displayName}
            required
            maxLength={50}
            placeholder="회의 메모"
            onChange={(e) => setAdding({ ...adding, displayName: e.target.value })}
          />
        </label>
        <label>
          순서 (비우면 맨 뒤)
          <input
            type="number"
            min={0}
            max={9999}
            value={adding.sortOrder}
            onChange={(e) => setAdding({ ...adding, sortOrder: e.target.value })}
          />
        </label>
        <label className={styles.wide}>
          본문 틀 (비워도 됩니다)
          <textarea
            rows={4}
            value={adding.bodyTemplate}
            onChange={(e) => setAdding({ ...adding, bodyTemplate: e.target.value })}
          />
        </label>
        <div className={styles.wide}>
          <button type="submit" className={btn.primary} disabled={busy}>
            추가
          </button>
        </div>
      </form>
    </section>
  );
}
