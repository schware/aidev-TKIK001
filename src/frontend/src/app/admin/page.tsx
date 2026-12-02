"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import {
  ApiError,
  commitPending,
  getAdminStatus,
  runReindex,
  type AdminStatus,
  type ReindexReport,
} from "@/lib/api";
import { apiErrorMessage } from "@/lib/documents";
import styles from "./admin.module.css";

/** Re-index 확인 문장 */
const REINDEX_CONFIRM =
  "Re-index를 실행합니다.\nmd 파일을 모두 읽어 목록·검색 색인을 다시 만듭니다. 그동안 문서 저장은 잠깐 기다립니다.\n파일이 없는 색인 항목은 지워집니다(Git 이력에서 되살릴 수 있음).\n계속할까요?";

function time(v: string | null): string {
  return v ? new Date(v).toLocaleString("ko-KR") : "-";
}

/**
 * 관리 상태 화면 (OPS-07, TKIK001-D026·D027·D029). 소유자만 볼 수 있다(Spring Boot가 판단).
 *
 * - 서비스 버전·DB 스키마, 내 문서 색인 수
 * - Git 이력: 미커밋 변경(GIT_DIRTY), 마지막 commit, 마지막 실패, "남은 변경 commit" 버튼
 * - Re-index 버튼과 마지막 보고서(실패 항목, 지운 항목). 제목·본문은 없다
 * - INDEX_DIRTY·RECONCILE_REQUIRED는 서버 log에만 있으므로 "Re-index로 확인"을 안내한다
 */
export default function AdminPage() {
  const [status, setStatus] = useState<AdminStatus | null>(null);
  const [report, setReport] = useState<ReindexReport | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [login, setLogin] = useState(false);
  const [busy, setBusy] = useState(false);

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
        <p>
          로그인이 필요합니다. <a href="/api/auth/oauth2/authorization/github">GitHub로 로그인</a>
        </p>
      </main>
    );

  return (
    <main>
      <p>
        <Link href="/documents">← 내 문서</Link>
      </p>
      <h1>관리 상태</h1>
      {error && <p role="alert">{error}</p>}
      {!status && !error && <p>불러오는 중…</p>}
      {status && (
        <>
          <section className={styles.section}>
            <h2>서비스</h2>
            <dl className={styles.grid}>
              <dt>버전</dt>
              <dd>{status.version}</dd>
              <dt>DB 스키마</dt>
              <dd>{status.schemaVersion}</dd>
              <dt>서버 시각</dt>
              <dd>{time(status.serverTime)}</dd>
              <dt>내 문서 색인</dt>
              <dd>{status.indexedDocuments}건</dd>
            </dl>
          </section>

          <section className={styles.section}>
            <h2>변경 이력 (Git)</h2>
            <dl className={styles.grid}>
              <dt>사용 가능</dt>
              <dd>{status.git.available ? "예" : "아니요 (서버 log 확인)"}</dd>
              <dt>미커밋 변경</dt>
              <dd className={status.git.uncommittedFiles > 0 ? styles.warn : undefined}>
                {status.git.uncommittedFiles < 0 ? "알 수 없음" : `${status.git.uncommittedFiles}개 파일`}
              </dd>
              <dt>마지막 commit</dt>
              <dd>{time(status.git.lastCommitAt)}</dd>
              <dt>마지막 실패</dt>
              <dd className={status.git.lastFailure ? styles.warn : undefined}>
                {status.git.lastFailure ? `${status.git.lastFailure} (${time(status.git.lastFailureAt)})` : "없음"}
              </dd>
            </dl>
            {status.git.uncommittedFiles > 0 && (
              <button type="button" disabled={busy} onClick={() => void act(commitPending)}>
                남은 변경 지금 commit
              </button>
            )}
          </section>

          <section className={styles.section}>
            <h2>Re-index</h2>
            <p className={styles.note}>
              &quot;파일은 저장됐지만 목록·검색에 반영되지 않았습니다&quot;(INDEX_DIRTY)나 목록이 이상할 때 실행합니다.
            </p>
            <button
              type="button"
              disabled={busy}
              onClick={() => {
                if (window.confirm(REINDEX_CONFIRM)) void act(runReindex);
              }}
            >
              {busy ? "실행 중…" : "Re-index 실행"}
            </button>
            {report && <ReportView report={report} />}
          </section>
        </>
      )}
    </main>
  );
}

function ReportView({ report }: { report: ReindexReport }) {
  return (
    <div className={styles.report}>
      <p className={report.status === "OK" ? undefined : styles.warn}>
        {report.status === "OK" ? "완료" : "검사 실패 — 색인을 바꾸지 않았습니다"} · {time(report.finishedAt)} · 파일{" "}
        {report.scanned}개, 추가 {report.added}, 수정 {report.updated}, 삭제 {report.removed.length}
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
      {report.removed.length > 0 && (
        <>
          <h3>파일이 없어 색인에서 지운 항목</h3>
          <p className={styles.note}>파일을 되살리려면 서버의 Git 이력에서 이 경로를 찾습니다(docs/design/backend.md).</p>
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
