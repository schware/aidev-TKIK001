import ReactMarkdown, { defaultUrlTransform } from "react-markdown";
import rehypeHighlight from "rehype-highlight";
import rehypeSanitize from "rehype-sanitize";
import remarkGfm from "remark-gfm";
import styles from "./markdown.module.css";

/** 링크·이미지에 허용하는 주소: http, https, mailto, 상대 경로·#앵커 (SEC-05, TKIK001-D021) */
const SAFE_URL = /^(https?:\/\/|mailto:|\/(?!\/)|#|\.{0,2}\/|[^:]*$)/i;

/**
 * 주소가 안전한지 보고, 아니면 빈 문자열을 돌려준다.
 * react-markdown 기본 변환을 먼저 거친 뒤 허용 목록을 한 번 더 본다.
 *
 * @param url Markdown에 쓰인 주소
 * @returns 허용하면 원래 주소, 아니면 빈 문자열
 */
export function safeUrl(url: string): string {
  const base = defaultUrlTransform(url);
  const u = base.trim();
  if (!u || u.startsWith("//")) return ""; // 프로토콜 상대 주소(//evil.example)는 외부로 나간다
  return SAFE_URL.test(u) ? base : "";
}

/**
 * Markdown 원문을 화면으로 그린다 (ARC-09, TKIK001-D021).
 *
 * 내 문서 화면, 공개 문서, 편집 미리보기가 모두 이 컴포넌트 하나를 쓴다(D021 결론 3).
 * - Markdown 안의 생 HTML은 그리지 않는다(`skipHtml`).
 * - `rehype-sanitize`(GitHub 허용 목록)로 정제한 뒤 `rehype-highlight`로 코드 색을 입힌다.
 *   순서가 반대면 정제가 색상 클래스를 지운다.
 * - 링크·이미지 주소는 {@link safeUrl}만 통과한다(`javascript:`, `data:` 등 제거).
 * - HTML 문자열과 `dangerouslySetInnerHTML`을 쓰지 않는다.
 *
 * @param props.source Markdown 원문
 */
export function Markdown({ source }: { source: string }) {
  return (
    <div className={styles.markdown}>
      <ReactMarkdown
        skipHtml
        remarkPlugins={[remarkGfm]}
        rehypePlugins={[rehypeSanitize, [rehypeHighlight, { detect: false }]]}
        urlTransform={safeUrl}
      >
        {source}
      </ReactMarkdown>
    </div>
  );
}
