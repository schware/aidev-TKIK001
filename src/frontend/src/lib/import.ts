/**
 * 파일 내용을 작성 화면으로 불러온다 (#31: AI Agent가 만든 md 파일로 새 문서 만들기).
 *
 * 파일은 서버로 보내지 않는다. 브라우저가 읽어 폼에 채우고, 저장은 기존 저장 API와 검사를 그대로 거친다.
 * 앱이 외부 AI에 내용을 보내지 않는 원칙(TKIK001-D017 결론 7)은 그대로다. 사람이 가져온 결과를 넣는 기능이다.
 */

/** 쿼리 틀 안에서 쿼리를 넣을 자리 */
const EMPTY_SQL_BLOCK = "```sql\n\n```";

/** `query` 유형이 없을 때 쓰는 쿼리 틀 (V3 migration의 기본값과 같다, TKIK001-D017) */
export const DEFAULT_QUERY_TEMPLATE = "# Summary\n\n\n\n# Query\n\n```sql\n\n```\n";

/** 불러올 수 있는 확장자 (Sun&Moon 2026-12-03: md, sql, txt) */
export const IMPORT_EXTENSIONS = [".md", ".sql", ".txt"] as const;

/** 파일 선택 창에 줄 값 */
export const IMPORT_ACCEPT = ".md,.sql,.txt,text/markdown,text/plain";

/** 불러올 수 있는 최대 크기 (문서 파일 상한과 같음, DOC-06) */
export const IMPORT_MAX_BYTES = 1024 * 1024;

/** 불러온 결과 */
export type Imported = {
  /** sql 파일이면 "sql". 쿼리 틀에 넣었다 */
  kind: "text" | "sql";
  /** 본문 (LF 줄바꿈) */
  body: string;
  /** 첫 줄 `# 제목`에서 찾은 제목. 없으면 null */
  title: string | null;
  /** 맨 위 Front Matter를 뗐는지 */
  frontMatterRemoved: boolean;
  /** CP949(EUC-KR)로 읽었는지 */
  cp949: boolean;
};

/** 불러올 수 없을 때 화면에 보일 이유를 담는다. */
export class ImportError extends Error {}

/**
 * 바이트를 글자로 바꾼다. UTF-8로 읽고, 맞지 않으면 CP949(EUC-KR)로 읽는다.
 * Sun&Moon의 쿼리 템플릿(`docs/reference/sql.md`)이 CP949 + CRLF라서 둘 다 받는다(#31).
 * 맨 앞 BOM은 지우고 줄바꿈은 LF로 맞춘다.
 *
 * @param bytes 파일 내용
 * @returns 글자와 CP949로 읽었는지
 */
export function decodeText(bytes: Uint8Array): { text: string; cp949: boolean } {
  let text: string;
  let cp949 = false;
  try {
    text = new TextDecoder("utf-8", { fatal: true }).decode(bytes);
  } catch {
    text = new TextDecoder("euc-kr").decode(bytes);
    cp949 = true;
  }
  text = text.replace(/^﻿/, "").replace(/\r\n?/g, "\n");
  return { text, cp949 };
}

/**
 * 맨 위 Front Matter(`---` … `---`)를 뗀다. Front Matter는 서버가 만든다(TKIK001-D017).
 *
 * @param text 본문
 * @returns 뗀 본문과 뗐는지
 */
export function stripFrontMatter(text: string): { body: string; removed: boolean } {
  const m = /^---[ \t]*\n[\s\S]*?\n---[ \t]*(\n|$)/.exec(text);
  if (!m) return { body: text, removed: false };
  return { body: text.slice(m[0].length).replace(/^\n+/, ""), removed: true };
}

/**
 * 첫 번째 내용 줄이 `# 제목`이면 그 제목을 돌려준다.
 *
 * @param body 본문
 * @returns 제목(앞뒤 공백 제거, 200자까지). 없으면 null
 */
export function titleFromBody(body: string): string | null {
  const first = body.split("\n").find((l) => l.trim() !== "");
  const m = first ? /^#\s+(.+?)\s*#*\s*$/.exec(first) : null;
  return m ? m[1].slice(0, 200) : null;
}

/**
 * SQL을 쿼리 문서 틀(`# Summary` / `# Query` / ```` ```sql ````)에 넣는다(TKIK001-D017).
 *
 * @param sql 쿼리
 * @returns 본문
 */
export function wrapSql(sql: string, template: string = DEFAULT_QUERY_TEMPLATE): string {
  const query = sql.replace(/\s+$/, "");
  const block = `\`\`\`sql\n${query}\n\`\`\``;
  // 관리 화면에서 틀의 빈 sql 블록을 지웠으면 쿼리가 사라지지 않게 끝에 붙인다(TKIK001-D033 검토 R-2).
  // 바꿀 글자에 $가 있어도 그대로 들어가게 함수로 넘긴다.
  if (template.includes(EMPTY_SQL_BLOCK)) return template.replace(EMPTY_SQL_BLOCK, () => block);
  const base = template.replace(/\s+$/, "");
  return `${base ? `${base}\n\n` : ""}${block}\n`;
}

/**
 * 파일 하나를 불러온다.
 *
 * @param name  파일 이름 (확장자로 종류를 본다)
 * @param bytes 파일 내용
 * @param queryTemplate .sql 파일을 넣을 쿼리 틀 (`query` 유형의 본문 틀, TKIK001-D033). 없으면 기본 틀
 * @returns 불러온 결과
 * @throws ImportError 확장자가 맞지 않거나 1 MiB를 넘을 때
 */
export function importFile(name: string, bytes: Uint8Array, queryTemplate?: string): Imported {
  const ext = name.toLowerCase().slice(name.lastIndexOf("."));
  if (!(IMPORT_EXTENSIONS as readonly string[]).includes(ext)) {
    throw new ImportError(`${IMPORT_EXTENSIONS.join(", ")} 파일만 불러올 수 있습니다.`);
  }
  if (bytes.length > IMPORT_MAX_BYTES) {
    throw new ImportError("파일이 1 MiB를 넘어 불러올 수 없습니다(DOC-06). 내용을 나눠 주세요.");
  }
  const { text, cp949 } = decodeText(bytes);
  if (ext === ".sql") {
    return { kind: "sql", body: wrapSql(text, queryTemplate), title: null, frontMatterRemoved: false, cp949 };
  }
  const { body, removed } = stripFrontMatter(text);
  return { kind: "text", body, title: titleFromBody(body), frontMatterRemoved: removed, cp949 };
}

/**
 * 브라우저 파일을 바이트로 읽는다.
 *
 * @param file 고른 파일
 * @returns 내용
 */
export function readFileBytes(file: Blob): Promise<Uint8Array> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(new Uint8Array(reader.result as ArrayBuffer));
    reader.onerror = () => reject(reader.error ?? new Error("파일을 읽지 못했습니다."));
    reader.readAsArrayBuffer(file);
  });
}
