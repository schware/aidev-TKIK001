import { NextResponse, type NextRequest } from "next/server";
import { fetchPublicDocument } from "@/lib/backend";
import { idFromKey, needsRedirect } from "@/lib/public-key";

/**
 * 공개 문서 주소를 정식 주소로 301 안내한다 (TKIK001-D016 결론 4).
 *
 * 제목이 바뀌어 slug가 달라졌거나 전체 UUID로 들어온 요청을 API가 준 정식 `path`로 보낸다.
 * 모양이 틀렸거나 공개 문서가 아니면 여기서 404를 준다. 페이지는 Suspense로 나눠 보내서 상태 코드가
 * 먼저 200으로 나가 버리므로, 404 상태는 페이지보다 먼저 여기서 정해야 한다.
 * Spring Boot 오류면 페이지로 넘겨 오류 화면을 그리게 한다.
 *
 * @param request 들어온 요청 (`/p/:key`만)
 * @returns 301, 404 응답 또는 다음 단계
 */
export async function proxy(request: NextRequest) {
  const path = request.nextUrl.pathname;
  let key: string;
  try {
    key = decodeURIComponent(path.substring("/p/".length));
  } catch {
    return notFound(); // 깨진 %-인코딩
  }
  const id = idFromKey(key);
  if (!id) return notFound();
  try {
    const doc = await fetchPublicDocument(id);
    if (!doc) {
      console.info("[proxy] public page status=404");
      return notFound();
    }
    if (needsRedirect(path, doc.path)) {
      console.info(`[proxy] public page status=301 id=${id}`);
      return NextResponse.redirect(new URL(doc.path, request.url), 301);
    }
  } catch {
    console.error("[proxy] public page backend error");
    // 페이지가 다시 불러 오류를 보여 준다.
  }
  return NextResponse.next();
}

/** 없는 공개 문서. 비공개인지 없는지는 구별하지 않는다(AUTHZ-03). */
function notFound() {
  return new NextResponse(
    '<!doctype html><html lang="ko"><meta charset="utf-8"><title>문서가 없습니다</title>' +
      '<body style="font-family:system-ui,sans-serif;padding:2rem"><h1>문서가 없습니다</h1>' +
      '<p>주소가 틀렸거나, 공개가 해제된 문서입니다.</p></body></html>',
    { status: 404, headers: { "Content-Type": "text/html; charset=utf-8" } },
  );
}

export const config = {
  matcher: "/p/:key",
};
