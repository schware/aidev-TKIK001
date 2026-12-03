"use client";

import { useCallback, useEffect, useState } from "react";
import {
  ApiError,
  commitPending,
  getAdminStatus,
  runReindex,
  type AdminStatus,
  type ReindexReport,
} from "@/lib/api";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { Icon } from "@/components/ui/Icon";
import { btn, Flash, Loading, LoginRequired } from "@/components/ui/parts";
import { Time } from "@/components/ui/Time";
import { apiErrorMessage } from "@/lib/documents";
import { DocumentTypesAdmin } from "./DocumentTypesAdmin";
import styles from "./admin.module.css";

/** Re-index 확인 문장 */
const REINDEX_CONFIRM =
  "md 파일을 모두 읽어 목록·검색 색인을 다시 만듭니다. 그동안 문서 저장은 잠깐 기다립니다.\n파일이 없는 색인 항목은 지워집니다(Git 이력에서 되살릴 수 있음).";

/**
 * 관리 상태 화면 (OPS-07, TKIK001-D026·D027·D029). 소유자만 볼 수 있다(Spring Boot가 판단).
 * 모양은 Cobalt Archive 시안(#25)의 카드 배치를 따르되, 지금 API에 있는 정보만 보인다(감사 이벤트 표·INDEX_DIRTY 개수는 없음).
 *
 * - 서비스 버전·DB 스키마, 내 문서 색인 수
 * - Git 이력: 미커밋 변경(GIT_DIRTY), 마지막 commit, 마지막 실패, "남은 변경 commit" 버튼
 * - Re-index 버튼과 마지막 보고서(실패 항목, 지운 항목). 제목·본문은 없다
 * - INDEX_DIRTY·RECONCILE_REQUIRED는 서버 log에만 있으므로 "Re-index로 확인"을 안내한다
 * - 문서 유형 관리 ({@link DocumentTypesAdmin}, TKIK001-D033). Re-index가 새 유형을 등록하면 목록을 다시 받는다
 */
export default function AdminPage() {
  const [status, setStatus] = useState<AdminStatus | null>(null);
  const [report, setReport] = useState<ReindexReport | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [login, setLogin] = useState(false);
  const [busy, setBusy] = useState(false);
  const [confirm, setConfirm] = useState(false);

  const load = useCallback(() => {
    getAdminStatus()
      .then((s) => {
        setStatus(s);
        setReport((r) => r ?? s.lastReindex);
      })
      .catch((err: unknown) => {
        if (err instanceof ApiError && err.status === 401) setLogin(true);
        else setError(apiErrorMessage(err));
      });
  }, []);

  useEffect(load, [load]);

  const act = async (action: () => Promise<unknown>) => {
    setBusy(true);
    setError(null);
    try {
      const result = await action();
      if (result && typeof result === "object" && "scanned" in result) setReport(result as ReindexReport);
      load();
    } catch (err) {
      setError(apiErrorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  if (login)
    return (
      <main>
        <LoginRequired />
      </main>
    );

  const gitDirty = status !== null && (status.git.uncommittedFiles > 0 || !status.git.available);
  const last = report ?? status?.lastReindex ?? null;

  return (
    <main className={styles.page}>
      <div className={styles.head}>
        <div>
          <h1 className={styles.title}>시스템 상태 및 Re-index 관리</h1>
          <p className={styles.lead}>
            상태는 따로 저장하지 않고 볼 때 계산합니다. 운영 로그에는 비공개 문서의 제목·본문을 남기지 않습니다(OPS-07).
          </p>
        </div>
        <button type="button" className={btn.primary} disabled={busy || !status} onClick={() => setConfirm(true)}>
          <Icon name="sync" />
          {busy ? "실행 중…" : "Re-index 실행"}
        </button>
      </div>

      {error && <Flash tone="error">{error}</Flash>}
      {!status && !error && <Loading />}
      {status && (
        <>
          <section className={styles.cards} aria-label="상태">
            <article className={styles.card}>
              <header className={styles.cardHead}>
                <span>서비스</span>
                <span className={`${styles.pill} ${styles.ok}`}>정상</span>
              </header>
              <dl className={styles.facts}>
                <dt>버전</dt>
                <dd className={styles.mono}>{status.version}</dd>
                <dt>DB 스키마</dt>
                <dd className={styles.mono}>v{status.schemaVersion}</dd>
                <dt>서버 시각</dt>
                <dd>
                  <Time iso={status.serverTime} mode="exact" />
                </dd>
              </dl>
            </article>

            <article className={styles.card}>
              <header className={styles.cardHead}>
                <span>문서 색인</span>
                <span className={`${styles.pill} ${styles.neutral}`}>{status.indexedDocuments}건</span>
              </header>
              <dl className={styles.facts}>
                <dt>내 문서 색인</dt>
                <dd>{status.indexedDocuments}건 (보관 제외)</dd>
                <dt>INDEX_DIRTY</dt>
                <dd className={styles.small}>서버 log에만 남습니다. 목록이 이상하면 Re-index로 고칩니다(TKIK001-D026).</dd>
              </dl>
            </article>

            <article className={styles.card}>
              <header className={styles.cardHead}>
                <span>변경 이력 (Git, 원격 없음)</span>
                <span className={`${styles.pill} ${gitDirty ? styles.warn : styles.ok}`}>
                  {!status.git.available ? "사용 불가" : gitDirty ? `GIT_DIRTY: ${status.git.uncommittedFiles}` : "CLEAN"}
                </span>
              </header>
              <dl className={styles.facts}>
                <dt>미커밋 변경</dt>
                <dd>{status.git.uncommittedFiles < 0 ? "알 수 없음" : `${status.git.uncommittedFiles}개 파일`}</dd>
                <dt>마지막 commit</dt>
                <dd>{status.git.lastCommitAt ? <Time iso={status.git.lastCommitAt} mode="exact" /> : "-"}</dd>
                <dt>마지막 실패</dt>
                <dd className={status.git.lastFailure ? styles.danger : undefined}>
                  {status.git.lastFailure ? (
                    <>
                      {status.git.lastFailure}
                      {status.git.lastFailureAt && (
                        <>
                          {" "}
                          (<Time iso={status.git.lastFailureAt} mode="exact" />)
                        </>
                      )}
                    </>
                  ) : (
                    "없음"
                  )}
                </dd>
              </dl>
              {status.git.uncommittedFiles > 0 && (
                <button type="button" className={btn.base} disabled={busy} onClick={() => void act(commitPending)}>
                  남은 변경 지금 commit
                </button>
              )}
            </article>

            <article className={styles.card}>
              <header className={styles.cardHead}>
                <span>마지막 Re-index</span>
                {last ? (
                  <span className={`${styles.pill} ${last.status === "OK" ? styles.ok : styles.bad}`}>
                    {last.status === "OK" ? "완료" : "검사 실패"}
                  </span>
                ) : (
                  <span className={`${styles.pill} ${styles.neutral}`}>기록 없음</span>
                )}
              </header>
              {last ? (
                <dl className={styles.facts}>
                  <dt>끝난 시각</dt>
                  <dd>
                    <Time iso={last.finishedAt} mode="exact" />
                  </dd>
                  <dt>결과</dt>
                  <dd className={styles.mono}>
                    파일 {last.scanned} · 추가 {last.added} · 수정 {last.updated} · 삭제 {last.removed.length}
                  </dd>
                </dl>
              ) : (
                <p className={styles.small}>아직 실행하지 않았습니다.</p>
              )}
            </article>
          </section>

          <section className={styles.report}>
            <header className={styles.reportHead}>
              <h2>최근 Re-index 보고서</h2>
              <span className={styles.tag}>유지보수 잠금 안에서 실행</span>
            </header>
            <dl className={styles.reportFacts}>
              <dt>검사 대상</dt>
              <dd className={styles.mono}>private/, public/</dd>
              <dt>제외</dt>
              <dd className={styles.mono}>.archive/, .git, symlink</dd>
              <dt>실행 방식</dt>
              <dd>모든 파일을 먼저 검사하고, 통과하면 파일 기준으로 색인을 바꿉니다. 실패하면 색인을 바꾸지 않습니다(TKIK001-D029).</dd>
            </dl>
            {last ? <ReportView report={last} /> : <p className={styles.small}>보고서가 없습니다.</p>}
          </section>

          <DocumentTypesAdmin refreshKey={report?.finishedAt} />
        </>
      )}

      <ConfirmDialog
        open={confirm}
        title="Re-index를 실행할까요?"
        message={REINDEX_CONFIRM}
        confirmLabel="Re-index 실행"
        onClose={() => setConfirm(false)}
        onConfirm={() => {
          setConfirm(false);
          void act(runReindex);
        }}
      />
    </main>
  );
}

function ReportView({ report }: { report: ReindexReport }) {
  return (
    <div className={styles.reportBody}>
      <p className={report.status === "OK" ? styles.small : styles.danger}>
        {report.status === "OK" ? "완료" : "검사 실패 — 색인을 바꾸지 않았습니다"} · <Time iso={report.finishedAt} mode="exact" /> ·
        파일 {report.scanned}개, 추가 {report.added}, 수정 {report.updated}, 삭제 {report.removed.length}
      </p>
      {report.errors.length > 0 && (
        <>
          <h3>실패 항목</h3>
          <ul>
            {report.errors.map((e, i) => (
              <li key={i}>
                <code>{e.path}</code> — {e.reason}
              </li>
            ))}
          </ul>
        </>
      )}
      {report.registeredTypes.length > 0 && (
        <>
          <h3>새로 등록한 유형</h3>
          <p className={styles.small}>
            md 파일에 있는데 유형 목록에 없던 코드입니다(TKIK001-D033). 오타라면 그 파일의 유형을 고치고, 맞다면 아래 문서 유형에서 표시
            이름을 정해 주세요.
          </p>
          <ul>
            {report.registeredTypes.map((code) => (
              <li key={code}>
                <code>{code}</code>
              </li>
            ))}
          </ul>
        </>
      )}
      {report.removed.length > 0 && (
        <>
          <h3>파일이 없어 색인에서 지운 항목</h3>
          <p className={styles.small}>파일을 되살리려면 서버의 Git 이력에서 이 경로를 찾습니다(docs/design/backend.md).</p>
          <ul>
            {report.removed.map((r) => (
              <li key={r.uuid}>
                <code>{r.path}</code>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  );
}
