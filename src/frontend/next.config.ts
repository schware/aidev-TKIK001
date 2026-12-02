import type { NextConfig } from "next";

/**
 * Spring Boot API 주소. 브라우저는 Next.js만 보고, `/api/*`는 여기로 넘긴다(ARC-08, TKIK001-D007).
 * rewrites는 `next build` 때 정해지므로 이미지 빌드 인자(BACKEND_URL)로 넣는다. 기본값은 Compose 안의 backend 서비스.
 */
const backendUrl = process.env.BACKEND_URL ?? "http://backend:8080";

/**
 * 모든 화면에 붙이는 보안 헤더 (SEC-03, TKIK001-D030).
 * - 다른 사이트의 스크립트, iframe으로 끼워 넣기, 플러그인, <base> 변경, 다른 곳으로 보내는 폼을 막는다.
 * - Next.js 인라인 스크립트는 허용한다('unsafe-inline', nonce 방식은 쓰지 않음).
 * - 공개 문서의 외부 https 이미지는 허용한다(TKIK001-D021 미해결 질문 1).
 * - GitHub 로그인은 /api/auth/... 로 페이지 이동 뒤 302라 form-action에 github.com을 둔다.
 */
export const CONTENT_SECURITY_POLICY = [
  "default-src 'self'",
  "script-src 'self' 'unsafe-inline'",
  "style-src 'self' 'unsafe-inline'",
  "img-src 'self' data: https:",
  "connect-src 'self'",
  "font-src 'self'",
  "object-src 'none'",
  "frame-ancestors 'none'",
  "base-uri 'self'",
  "form-action 'self' https://github.com",
].join("; ");

const nextConfig: NextConfig = {
  /* create-next-app 기본값 */
  cacheComponents: true,
  partialPrefetching: true,
  // 컨테이너 이미지에 필요한 파일만 담는다(.next/standalone).
  output: "standalone",
  // 응답 헤더에 X-Powered-By를 넣지 않는다.
  poweredByHeader: false,
  async headers() {
    return [
      {
        source: "/:path*",
        headers: [
          { key: "Content-Security-Policy", value: CONTENT_SECURITY_POLICY },
          { key: "X-Content-Type-Options", value: "nosniff" },
          { key: "Referrer-Policy", value: "same-origin" },
        ],
      },
    ];
  },
  async rewrites() {
    return [
      {
        source: "/api/:path*",
        destination: `${backendUrl}/api/:path*`,
      },
    ];
  },
};

export default nextConfig;
