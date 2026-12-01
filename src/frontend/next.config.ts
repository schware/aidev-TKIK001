import type { NextConfig } from "next";

/**
 * Spring Boot API 주소. 브라우저는 Next.js만 보고, `/api/*`는 여기로 넘긴다(ARC-08, TKIK001-D007).
 * rewrites는 `next build` 때 정해지므로 이미지 빌드 인자(BACKEND_URL)로 넣는다. 기본값은 Compose 안의 backend 서비스.
 */
const backendUrl = process.env.BACKEND_URL ?? "http://backend:8080";

const nextConfig: NextConfig = {
  /* create-next-app 기본값 */
  cacheComponents: true,
  partialPrefetching: true,
  // 컨테이너 이미지에 필요한 파일만 담는다(.next/standalone).
  output: "standalone",
  // 응답 헤더에 X-Powered-By를 넣지 않는다.
  poweredByHeader: false,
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
