"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Icon, LogoMark } from "@/components/ui/Icon";
import { LOGIN_PATH } from "@/lib/login";
import { useSession } from "@/lib/session";
import styles from "./login.module.css";

/**
 * 로그인 상자 (#30).
 *
 * - "GitHub로 소유자 로그인": GitHub OAuth 경로로 페이지 이동(fetch 아님, D013).
 * - `?login=denied`: 서버가 소유자가 아닌 계정을 거부하고 홈으로 돌려보내면, 홈이 이 화면으로 넘긴다(Sun&Moon 2026-12-03 A안).
 * - 이미 로그인했으면 내 문서로 가는 링크를 보인다.
 * - 안내 세 줄은 결정 기록(D013, D014, D003·D004)을 사람 말로 옮긴 것이다. 설정 변수 이름은 보이지 않는다.
 */
export function LoginCard() {
  const denied = useSearchParams().get("login") === "denied";
  const session = useSession();
  const owner = session.kind === "ready" && session.me.authenticated;

  return (
    <div className={styles.wrap}>
      <div className={styles.brand}>
        <span className={styles.logo}>
          <LogoMark size={26} />
        </span>
        <h1 className={styles.name}>AI Thinking Archive</h1>
        <p className={styles.tagline}>소유자 1명의 개인 Markdown 생각 아카이브</p>
      </div>

      <section className={styles.card} aria-labelledby="login-title">
        <h2 id="login-title" className={styles.cardTitle}>
          소유자 인증
        </h2>
        <p className={styles.cardText}>
          가입이나 승인 절차는 없습니다. 이 아카이브에 등록된 소유자의 GitHub 계정만 로그인할 수 있습니다.
        </p>

        {denied && (
          <div className={styles.denied} role="alert">
            <strong>
              <Icon name="alert" /> 로그인이 거부되었습니다
            </strong>
            <span>등록된 소유자 계정이 아니어서 계정을 만들지 않았습니다. 공개 문서만 읽을 수 있습니다.</span>
          </div>
        )}

        {owner ? (
          <Link href="/documents" className={styles.loginButton}>
            <Icon name="doc" />
            {session.me.login} 으로 로그인됨 · 내 문서로
          </Link>
        ) : (
          <a href={LOGIN_PATH} className={styles.loginButton}>
            <Icon name="login" />
            GitHub로 소유자 로그인
          </a>
        )}

        <dl className={styles.facts}>
          <div>
            <dt>OAuth 경로 (D013)</dt>
            <dd className={styles.mono}>{LOGIN_PATH}</dd>
          </div>
          <div>
            <dt>세션 (D014)</dt>
            <dd>서버 메모리에 둡니다. 서버를 다시 시작하면 다시 로그인합니다.</dd>
          </div>
          <div>
            <dt>접속 경계 (D003·D004)</dt>
            <dd>등록된 IP에서만 열립니다 · HTTP로 운영합니다.</dd>
          </div>
        </dl>

        <Link href="/p" className={styles.back}>
          <Icon name="arrowLeft" /> 공개 아카이브로 돌아가기
        </Link>
      </section>
    </div>
  );
}
