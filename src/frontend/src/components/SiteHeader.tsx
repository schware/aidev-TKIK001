"use client";

import Link from "next/link";
import { usePathname, useSearchParams } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { LOGIN_PATH, logout, useSession } from "@/lib/session";
import { Icon, LogoMark } from "./ui/Icon";
import styles from "./site-header.module.css";

/** 머리글 메뉴. `owner`는 소유자 로그인 상태에서만 보인다. */
const NAV = [
  { href: "/documents", label: "내 문서", icon: "doc", owner: true },
  { href: "/p", label: "공개 아카이브", icon: "globe", owner: false },
  { href: "/admin", label: "관리 상태", icon: "gear", owner: true },
] as const;

function isActive(pathname: string, href: string): boolean {
  return pathname === href || pathname.startsWith(`${href}/`);
}

/**
 * 모든 화면 위의 머리글 막대 (#25).
 *
 * - 모양은 Cobalt Archive 시안(docs/design/stitch_ui)을 따른다: 밝은 막대, 파란 네모 로고, 아이콘 달린 메뉴.
 * - 왼쪽: 로고 + 이름(홈 링크), 메뉴(내 문서·공개 아카이브·관리 상태). 지금 화면의 메뉴는 강조(`aria-current`).
 * - 오른쪽: 비로그인이면 "GitHub로 로그인", 소유자면 로그인명·"소유자" + "새 문서 작성" + 첫 글자 동그라미(누르면 로그아웃).
 *   프로필 사진은 GitHub에서 불러오지 않는다(방문마다 GitHub에 요청이 가지 않게, Sun&Moon 2026-12-02).
 * - 좁은 화면: 이름과 메뉴를 숨기고 ☰ 버튼으로 펼친다.
 * - 로그인이 거부되어 `/?login=denied`로 돌아오면 안내를 보인다.
 * 주소(`usePathname`, `useSearchParams`)를 읽으므로 layout에서 Suspense로 감싼다.
 * 메뉴를 보일지는 화면 편의일 뿐이고, 권한 판단은 Spring Boot가 한다(AUTHZ-02).
 */
export function SiteHeader() {
  const pathname = usePathname();
  const session = useSession();
  const denied = useSearchParams().get("login") === "denied";
  // 메뉴를 펼친 화면 주소. 다른 화면으로 가면 주소가 달라져 저절로 닫힌다.
  const [menuOpenAt, setMenuOpenAt] = useState<string | null>(null);
  const menuOpen = menuOpenAt === pathname;
  const [logoutError, setLogoutError] = useState<string | null>(null);
  const account = useRef<HTMLDetailsElement>(null);

  // 다른 화면으로 가면 계정 메뉴(<details>)를 닫는다.
  useEffect(() => {
    if (account.current) account.current.open = false;
  }, [pathname]);

  const owner = session.kind === "ready" && session.me.authenticated;
  const login = owner ? (session.me.login ?? "") : "";

  const doLogout = () => {
    setLogoutError(null);
    logout().catch((err: unknown) => setLogoutError(err instanceof Error ? err.message : String(err)));
  };

  return (
    <>
      <header className={styles.bar}>
        <div className={styles.inner}>
          <button
            type="button"
            className={styles.menuButton}
            aria-label="메뉴"
            aria-expanded={menuOpen}
            onClick={() => setMenuOpenAt(menuOpen ? null : pathname)}
          >
            <Icon name="menu" size={18} />
          </button>
          <Link href="/" className={styles.brand} aria-label="AI Thinking Archive 홈">
            <span className={styles.logo}>
              <LogoMark size={18} />
            </span>
            <span className={styles.brandName}>AI Thinking Archive</span>
          </Link>
          <nav className={`${styles.nav} ${menuOpen ? styles.navOpen : ""}`} aria-label="주 메뉴">
            {NAV.filter((n) => !n.owner || owner).map((n) => (
              <Link
                key={n.href}
                href={n.href}
                className={styles.navLink}
                aria-current={isActive(pathname, n.href) ? "page" : undefined}
              >
                <Icon name={n.icon} />
                {n.label}
              </Link>
            ))}
          </nav>
          <div className={styles.right}>
            {session.kind === "ready" && !owner && (
              <a href={LOGIN_PATH} className={styles.login}>
                GitHub로 로그인
              </a>
            )}
            {owner && (
              <>
                <span className={styles.who}>
                  <span className={styles.dot} aria-hidden="true" />
                  <span className={styles.whoName}>{login}</span>
                  <span className={styles.whoRole}>소유자</span>
                </span>
                <Link href="/documents/new" className={styles.newButton}>
                  <Icon name="plus" />
                  <span className={styles.newLabel}>새 문서 작성</span>
                </Link>
                <details className={styles.account} ref={account}>
                  <summary className={styles.avatar} aria-label={`계정 ${login}`}>
                    {(login[0] ?? "?").toUpperCase()}
                  </summary>
                  <div className={styles.dropdown}>
                    <p className={styles.dropdownHead}>
                      <strong>{login}</strong>
                      <span>소유자</span>
                    </p>
                    <button type="button" className={styles.dropdownItem} onClick={doLogout}>
                      <Icon name="signOut" />
                      로그아웃
                    </button>
                  </div>
                </details>
              </>
            )}
          </div>
        </div>
      </header>
      {denied && (
        <p className={styles.notice} role="alert">
          로그인이 거부되었습니다. 소유자 계정만 로그인할 수 있습니다.
        </p>
      )}
      {session.kind === "error" && (
        <p className={styles.notice} role="alert">
          로그인 상태를 확인하지 못했습니다: {session.message}
        </p>
      )}
      {logoutError && (
        <p className={styles.notice} role="alert">
          {logoutError}
        </p>
      )}
    </>
  );
}

/** 머리글을 그리기 전(서버 그림·주소 확인 전)에 보이는 빈 막대. 높이가 같아 화면이 흔들리지 않는다. */
export function SiteHeaderFallback() {
  return (
    <header className={styles.bar}>
      <div className={styles.inner}>
        <span className={styles.brand}>
          <span className={styles.logo}>
            <LogoMark size={18} />
          </span>
          <span className={styles.brandName}>AI Thinking Archive</span>
        </span>
      </div>
    </header>
  );
}
