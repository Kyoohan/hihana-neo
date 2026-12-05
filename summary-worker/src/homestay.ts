/**
 * 귀가·귀교 보정 (2026-12-05) — 앱에 하드코딩한 학사 달력(SemesterCalendar)과 포털 학사일정의 귀가·귀교에, 운영 도구에서
 * 그때그때 더하거나 빼는 목록입니다. 학교가 귀가일을 새로 정하거나 취소해도 앱 업데이트 없이 반영되게.
 *   GET    /homestay (x-app: hihana-neo) → { id, items: [...] } 또는 204(목록 없음)
 *   PUT    /homestay { items: [...] }     — 관리자 토큰(FEEDBACK_TOKEN). 목록 전체를 바꿔 끼웁니다(빈 목록이면 지움).
 *   DELETE /homestay                      — 관리자 토큰. 지움.
 * 항목: { date: "YYYY-MM-DD", kind: "leave" | "return", grades: [1,2,3] 중 일부(빈 목록 = 모든 학년),
 *         remove?: true  — 더하는 대신 그날 그 종류(귀가·귀교)를 무시(포털·하드코딩에 있어도),
 *         note?: "사유" — 운영 도구에서만 보는 메모 }
 * 앱은 공지를 확인할 때(실행·복귀, 5분에 한 번까지)와 백그라운드 확인 때 함께 읽어 저장해 두고, 귀가 계산에 합칩니다.
 */
import type { Env } from "./index";

const KEY = "homestay:extra";
const DATE = /^\d{4}-\d{2}-\d{2}$/;
const MAX_ITEMS = 200;

interface Item { date: string; kind: "leave" | "return"; grades: number[]; remove?: true; note?: string }

function json(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), { status, headers: { "content-type": "application/json; charset=utf-8" } });
}

async function authorized(req: Request, env: Env): Promise<boolean> {
  const auth = req.headers.get("authorization") ?? "";
  const token = env.FEEDBACK_TOKEN;
  if (!token || !auth.startsWith("Bearer ")) return false;
  const enc = (t: string) => crypto.subtle.digest("SHA-256", new TextEncoder().encode("h:" + t));
  const [a, b] = await Promise.all([enc(auth.slice(7)), enc(token)]);
  const x = new Uint8Array(a), y = new Uint8Array(b);
  let diff = 0;
  for (let i = 0; i < x.length; i++) diff |= x[i] ^ y[i];
  return diff === 0;
}

/** 항목 하나를 검사해 저장할 꼴로 — 틀리면 오류 코드(운영 도구가 사람 말로 바꿔 보여 줌). */
export function cleanItem(v: unknown): Item | string {
  if (typeof v !== "object" || v === null) return "item";
  const o = v as Record<string, unknown>;
  const date = typeof o.date === "string" ? o.date.trim() : "";
  if (!DATE.test(date) || Number.isNaN(Date.parse(date + "T00:00:00Z"))) return "date";
  if (o.kind !== "leave" && o.kind !== "return") return "kind";
  const grades = Array.isArray(o.grades) ? [...new Set(o.grades.map(Number))].sort() : [];
  if (grades.some((g) => ![1, 2, 3].includes(g))) return "grades";
  const item: Item = { date, kind: o.kind, grades };
  if (o.remove === true) item.remove = true;
  const note = typeof o.note === "string" ? o.note.trim().slice(0, 80) : "";
  if (note) item.note = note;
  return item;
}

export async function homestay(req: Request, env: Env): Promise<Response> {
  if (req.method === "GET") {
    if (req.headers.get("x-app") !== "hihana-neo") return json({ error: "forbidden" }, 403);
    // 공지·정책과 같은 1분 엣지 캐시 — 운영 도구에서 바꾸면 1분 안팎으로 퍼집니다.
    const raw = await env.SUMMARIES.get(KEY, { cacheTtl: 60 });
    if (!raw) return new Response(null, { status: 204 });
    return new Response(raw, { headers: { "content-type": "application/json; charset=utf-8" } });
  }
  if (!(await authorized(req, env))) return json({ error: "forbidden" }, 403);
  if (req.method === "DELETE") {
    await env.SUMMARIES.delete(KEY);
    return json({ ok: true });
  }
  if (req.method !== "PUT") return json({ error: "method" }, 405);
  let o: Record<string, unknown>;
  try {
    o = await req.json();
  } catch {
    return json({ error: "bad_json" }, 400);
  }
  if (!Array.isArray(o.items)) return json({ error: "items" }, 400);
  if (o.items.length > MAX_ITEMS) return json({ error: "too_many" }, 400);
  const items: Item[] = [];
  for (const raw of o.items) {
    const r = cleanItem(raw);
    if (typeof r === "string") return json({ error: r }, 400);
    // 같은 날·같은 종류·같은 더하기/빼기는 하나로(뒤의 것이 이김 — 학년·메모를 고친 것).
    const at = items.findIndex((i) => i.date === r.date && i.kind === r.kind && !!i.remove === !!r.remove);
    if (at >= 0) items[at] = r; else items.push(r);
  }
  if (items.length === 0) {
    await env.SUMMARIES.delete(KEY);
    return json({ ok: true, items: [] });
  }
  items.sort((a, b) => (a.date === b.date ? a.kind.localeCompare(b.kind) : a.date.localeCompare(b.date)));
  const doc = { id: new Date().toISOString().replace(/\.\d+Z$/, "Z"), items };
  await env.SUMMARIES.put(KEY, JSON.stringify(doc));
  return json(doc);
}
