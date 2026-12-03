"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useEffect, useState } from "react";
import { DocumentList, type DocumentListItem } from "@/components/DocumentList";
import { TagCloud } from "@/components/TagCloud";
import { Icon } from "@/components/ui/Icon";
import { Box, btn, EmptyState, Flash, layout, Loading } from "@/components/ui/parts";
import {
  getAdminStatus,
  listDocuments,
  listPublicDocuments,
  listPublicTags,
  type AdminStatus,
  type TagCount,
} from "@/lib/api";
import { typeName } from "@/lib/documents";
import { useDocumentTypes } from "@/lib/document-types";
import { INTRO, OWNER_RECENT, VISITOR_RECENT } from "@/lib/home";
import { useSession } from "@/lib/session";
import styles from "./home.module.css";

type Load<T> = { kind: "loading" } | { kind: "ready"; value: T } | { kind: "error"; message: string };

function errorText(err: unknown): string {
  return err instanceof Error ? err.message : String(err);
}

/**
 * 첫 화면 (#25: 로그인 여부에 따라 다르다).
 *
 * - 비로그인 방문자: 소개, 최근 공개 문서, Tag 모아보기. 공개 API(`/api/public/*`)만 부른다(TKIK001-D024).
 * - 소유자: 새 문서 버튼, 내 최근 문서, Git 이력에 문제가 있으면 경고 띠.
 * 무엇을 보여 줄지(권한)는 Spring Boot가 정한다. 여기서는 로그인 상태로 화면 갈래만 고른다.
 */
export default function Home() {
  return (
    <>
      <Suspense fallback={null}>
        <DeniedRedirect />
      </Suspense>
      <HomeBody />
    </>
  );
}

/**
 * 로그인이 거부되면 서버는 `/?login=denied`로 돌려보낸다(서버 설정, 바꾸지 않음).
 * 거부 안내와 다시 로그인하는 버튼이 한곳에 있도록 `/login?login=denied`로 넘긴다(#30, Sun&Moon 2026-12-03 A안).
 */
function DeniedRedirect() {
  const denied = useSearchParams().get("login") === "denied";
  const router = useRouter();
  useEffect(() => {
    if (denied) router.replace("/login?login=denied");
  }, [denied, router]);
  return null;
}

function HomeBody() {
  const session = useSession();
  if (session.kind === "loading") return <main><Loading /></main>;
  const owner = session.kind === "ready" && session.me.authenticated;
  return <main>{owner ? <OwnerHome /> : <VisitorHome />}</main>;
}

/** 비로그인 방문자 홈. 공개 API만 쓴다. */
function VisitorHome() {
  const [docs, setDocs] = useState<Load<DocumentListItem[]>>({ kind: "loading" });
  const [tags, setTags] = useState<TagCount[]>([]);

  useEffect(() => {
    listPublicDocuments()
      .then((items) =>
        setDocs({
          kind: "ready",
          value: items.slice(0, VISITOR_RECENT).map((d) => ({
            key: d.id,
            href: d.path,
            title: d.title,
            type: d.type,
            typeName: d.typeName,
            summary: d.summary,
            tags: d.tags,
            updatedAt: d.updatedAt,
          })),
        }),
      )
      .catch((err: unknown) => setDocs({ kind: "error", message: errorText(err) }));
    listPublicTags()
      .then(setTags)
      .catch(() => setTags([]));
  }, []);

  return (
    <>
      <section className={styles.hero}>
        <h1 className={styles.heroTitle}>AI Thinking Archive</h1>
        <p className={styles.heroText}>{INTRO}</p>
      </section>
      <div className={layout.split}>
        <Box
          title="최근 공개 문서"
          padded={false}
          footer={
            docs.kind === "ready" && docs.value.length > 0 ? <Link href="/p">공개 문서 전체 보기 →</Link> : undefined
          }
        >
          {docs.kind === "loading" && <Loading />}
          {docs.kind === "error" && (
            <div className={styles.pad}>
              <Flash tone="error">공개 문서를 불러오지 못했습니다: {docs.message}</Flash>
            </div>
          )}
          {docs.kind === "ready" && docs.value.length === 0 && (
            <EmptyState title="아직 공개한 글이 없습니다">곧 첫 글이 올라옵니다.</EmptyState>
          )}
          {docs.kind === "ready" && docs.value.length > 0 && (
            <DocumentList items={docs.value} tagHref={(t) => `/p?tag=${encodeURIComponent(t)}`} />
          )}
        </Box>
        <aside>
          <h2 className={layout.sideTitle}>
            <Icon name="tag" size={14} /> Tag
          </h2>
          {tags.length === 0 ? (
            <p className={layout.muted}>아직 Tag가 없습니다.</p>
          ) : (
            <TagCloud tags={tags} selected={null} hrefOf={(t) => `/p?tag=${encodeURIComponent(t)}`} />
          )}
        </aside>
      </div>
    </>
  );
}

/** 소유자 홈: 새 문서, 내 최근 문서, Git 이력 경고 */
function OwnerHome() {
  const [docs, setDocs] = useState<Load<DocumentListItem[]>>({ kind: "loading" });
  const [status, setStatus] = useState<AdminStatus | null>(null);
  const types = useDocumentTypes();

  useEffect(() => {
    listDocuments()
      .then((items) =>
        setDocs({
          kind: "ready",
          value: items.slice(0, OWNER_RECENT).map((d) => ({
            key: d.uuid,
            href: `/documents/${d.uuid}`,
            title: d.title,
            type: d.type,
            summary: d.summary,
            tags: d.tags,
            updatedAt: d.updatedAt,
            scope: d.scope,
          })),
        }),
      )
      .catch((err: unknown) => setDocs({ kind: "error", message: errorText(err) }));
    // 경고 띠용. 실패해도 홈은 그대로 보인다(관리 화면에서 자세히 본다).
    getAdminStatus()
      .then(setStatus)
      .catch(() => setStatus(null));
  }, []);

  const gitTrouble = status !== null && (!status.git.available || status.git.uncommittedFiles > 0);

  return (
    <>
      {gitTrouble && (
        <Flash tone="warning">
          <p>
            저장한 변경 중 아직 변경 이력(Git)에 남지 않은 것이 있습니다. <Link href="/admin">관리에서 확인하기 →</Link>
          </p>
        </Flash>
      )}
      <div className={styles.ownerHead}>
        <h1 className={styles.ownerTitle}>내 최근 문서</h1>
        <Link href="/documents/new" className={btn.primary}>
          <Icon name="plus" />새 문서
        </Link>
      </div>
      <Box
        padded={false}
        footer={docs.kind === "ready" && docs.value.length > 0 ? <Link href="/documents">내 문서 전체 보기 →</Link> : undefined}
      >
        {docs.kind === "loading" && <Loading />}
        {docs.kind === "error" && (
          <div className={styles.pad}>
            <Flash tone="error">목록을 불러오지 못했습니다: {docs.message}</Flash>
          </div>
        )}
        {docs.kind === "ready" && docs.value.length === 0 && (
          <EmptyState icon="pencil" title="아직 문서가 없습니다">
            <p>
              첫 생각을 남겨 보세요.{" "}
              <Link href="/documents/new" className={`${btn.primary} ${btn.small}`}>
                새 문서
              </Link>
            </p>
          </EmptyState>
        )}
        {docs.kind === "ready" && docs.value.length > 0 && <DocumentList items={docs.value.map((d) => ({ ...d, typeName: typeName(types, d.type) }))} />}
      </Box>
    </>
  );
}
