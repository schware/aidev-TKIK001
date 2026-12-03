import { STYLED_TYPES } from "@/lib/documents";

/**
 * 작은 선 아이콘 (#25). 아이콘 패키지·외부 이미지를 쓰지 않고 이 파일의 SVG만 쓴다(TKIK001-D022, CSP D030).
 * 모양은 이 프로젝트에서 직접 그렸다. 색은 글자색(`currentColor`)을 따른다.
 */
const PATHS = {
  plus: "M8 3v10M3 8h10",
  doc: "M4 1.5h5.5L12.5 4.5v10h-8.5zM9.5 1.5v3h3M6 8h4.5M6 10.5h4.5",
  sync: "M13.5 6.5A5.5 5.5 0 0 0 3.2 4.5M2.5 9.5a5.5 5.5 0 0 0 10.3 2M3 1.8v2.9h2.9M13 14.2v-2.9h-2.9",
  close: "M4 4l8 8M12 4l-8 8",
  arrowLeft: "M13 8H3M7 4 3 8l4 4",
  save: "M2.5 2.5h9l2 2v9h-11zM5 2.5v3.5h5V2.5M5 13.5V9.5h6v4",
  eye: "M1.5 8S4 3 8 3s6.5 5 6.5 5-2.5 5-6.5 5S1.5 8 1.5 8ZM8 10a2 2 0 1 0 0-4 2 2 0 0 0 0 4Z",
  folder: "M1.5 3.5h4.5l1.5 1.5h7v8h-13z",
  login: "M10 2.5h3v11h-3M2 8h8M7 5l3 3-3 3",
  search: "M7 12.5a5.5 5.5 0 1 1 0-11 5.5 5.5 0 0 1 0 11ZM11 11l3.5 3.5",
  tag: "M2 2.5v4.6c0 .3.1.5.3.7l6 6a1 1 0 0 0 1.4 0l4.1-4.1a1 1 0 0 0 0-1.4l-6-6a1 1 0 0 0-.7-.3H2.5a.5.5 0 0 0-.5.5ZM5 5h.01",
  lock: "M4 7.5h8v6H4zM5.5 7.5V5a2.5 2.5 0 0 1 5 0v2.5",
  globe: "M8 14.5a6.5 6.5 0 1 0 0-13 6.5 6.5 0 0 0 0 13ZM1.5 8h13M8 1.5c-2 2-2 11 0 13M8 1.5c2 2 2 11 0 13",
  clock: "M8 14.5a6.5 6.5 0 1 0 0-13 6.5 6.5 0 0 0 0 13ZM8 4.5V8l2.5 1.5",
  gear: "M8 10.2a2.2 2.2 0 1 0 0-4.4 2.2 2.2 0 0 0 0 4.4ZM8 1.5v1.6M8 12.9v1.6M1.5 8h1.6M12.9 8h1.6M3.4 3.4l1.1 1.1M11.5 11.5l1.1 1.1M3.4 12.6l1.1-1.1M11.5 4.5l1.1-1.1",
  menu: "M2 4h12M2 8h12M2 12h12",
  alert: "M8 1.8 14.6 13.5H1.4L8 1.8ZM8 6v3.5M8 11.5h.01",
  inbox: "M1.5 9.5 3.5 3h9l2 6.5v4h-13v-4ZM1.5 9.5h4l1 1.5h3l1-1.5h4",
  pencil: "M10.5 2.5l3 3L6 13H3v-3l7.5-7.5Z",
  archive: "M1.5 3h13v3h-13zM2.5 6v7.5h11V6M6 9h4",
  link: "M6.5 9.5a3 3 0 0 0 4.2 0l2.6-2.6a3 3 0 0 0-4.2-4.2L8 3.8M9.5 6.5a3 3 0 0 0-4.2 0L2.7 9.1a3 3 0 0 0 4.2 4.2L8 12.2",
  signOut: "M6 2.5H3v11h3M10 5l3 3-3 3M13 8H6",
  chevronDown: "M4 6l4 4 4-4",
  /* 문서 유형 (TKIK001-D017) */
  thought: "M6 12.5h4M6.5 14.5h3M8 1.5a4.5 4.5 0 0 0-2.5 8.2V11h5V9.7A4.5 4.5 0 0 0 8 1.5Z",
  design: "M2 14l3.5-1 8-8L11 2.5l-8 8L2 14ZM9.5 4l2.5 2.5",
  decision: "M8 14.5a6.5 6.5 0 1 0 0-13 6.5 6.5 0 0 0 0 13ZM5 8.2l2 2 4-4.2",
  query: "M8 5c3 0 5.5-.9 5.5-2S11 1 8 1 2.5 1.9 2.5 3 5 5 8 5ZM2.5 3v10c0 1.1 2.5 2 5.5 2s5.5-.9 5.5-2V3M2.5 8c0 1.1 2.5 2 5.5 2s5.5-.9 5.5-2",
} as const;

/** 아이콘 이름 */
export type IconName = keyof typeof PATHS;

/**
 * 아이콘 하나를 그린다. 글자 옆 장식이라 화면 읽기 프로그램에는 숨긴다(`aria-hidden`).
 *
 * @param props.name 아이콘 이름
 * @param props.size 픽셀 크기 (기본 16)
 */
export function Icon({ name, size = 16 }: { name: IconName; size?: number }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 16 16"
      fill="none"
      stroke="currentColor"
      strokeWidth={1.5}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
      style={{ flex: "none" }}
    >
      <path d={PATHS[name]} />
    </svg>
  );
}

/**
 * 문서 유형 아이콘.
 *
 * @param props.type 유형 코드
 * @param props.size 픽셀 크기
 */
export function TypeIcon({ type, size = 16 }: { type: string; size?: number }) {
  return <Icon name={STYLED_TYPES.includes(type) ? (type as IconName) : "doc"} size={size} />;
}

/**
 * 로고 마크: 점 하나에서 가지가 두 갈래로 뻗는다("생각이 가지를 친다", Sun&Moon 2026-12-02 확인).
 *
 * @param props.size 픽셀 크기 (기본 22)
 */
export function LogoMark({ size = 22 }: { size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" aria-hidden="true" focusable="false">
      <path d="M5 12h5M10 12l7-6.5M10 12l7 6.5" stroke="currentColor" strokeWidth={2} strokeLinecap="round" />
      <circle cx="4.5" cy="12" r="2.6" fill="currentColor" />
      <circle cx="10" cy="12" r="2.1" fill="currentColor" />
      <circle cx="18" cy="5" r="2.6" fill="currentColor" />
      <circle cx="18" cy="19" r="2.6" fill="currentColor" />
    </svg>
  );
}
