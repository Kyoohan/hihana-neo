/**
 * 의견 보내기 (2026-12-02) — 앱의 'HiHana Evo 정보 › 의견 보내기'가 보낸 글을 받아 두고, '하이하나 관리자' 앱이 읽습니다.
 *
 *   POST   /feedback          { message, contact?, platform, version, build?, device?, os?, info?, log? } → { ok }
 *                             x-app: hihana-neo. 사용자가 '기기 정보와 앱 기록 함께 보내기'를 끄면 info·log 없이 옵니다.
 *                             앱이 아이디·학번·이메일 꼴은 가려서 보냅니다. 90일 뒤 KV 가 지웁니다.
 *   GET    /feedback          (Authorization: Bearer FEEDBACK_TOKEN) → { items: [...] } 최근 것부터 100개까지
 *   DELETE /feedback/<id>     (같은 토큰) → { ok }
 *
 * 남용 막기: IP 마다 한 시간에 5번, 하루 전체 300번. 글 2,000자, 로그 60,000자까지.
 */
import type { Env } from "./index";

const PREFIX = "fb:";
const KEEP_SECONDS = 90 * 86_400;
const PER_IP_PER_HOUR = 5;
const PER_DAY = 300;
const MAX_MESSAGE = 2000;
const MAX_LOG = 60_000;
const MAX_INFO = 4000;

function json(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), { status, headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" } });
}

async function sha(text: string): Promise<string> {
  const d = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return [...new Uint8Array(d)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

async function authorized(req: Request, env: Env): Promise<boolean> {
  const auth = req.headers.get("authorization") ?? "";
  if (!env.FEEDBACK_TOKEN || !auth.startsWith("Bearer ")) return false;
  const [a, b] = await Promise.all([sha("t:" + auth.slice(7)), sha("t:" + env.FEEDBACK_TOKEN)]);
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

const clip = (v: unknown, n: number) => String(v ?? "").slice(0, n);
const line = (v: unknown, n: number) => clip(v, n).replace(/\s+/g, " ").trim();

async function counter(env: Env, key: string): Promise<number> {
  return Number((await env.SUMMARIES.get(key)) ?? 0) || 0;
}

export async function feedback(req: Request, env: Env, url: URL, ctx: ExecutionContext): Promise<Response> {
  if (url.pathname === "/feedback" && req.method === "POST") {
    if (req.headers.get("x-app") !== "hihana-neo") return json({ error: "forbidden" }, 403);
    let body: Record<string, unknown>;
    try {
      body = await req.json();
    } catch {
      return json({ error: "bad_json" }, 400);
    }
    const message = clip(body.message, MAX_MESSAGE).trim();
    if (!message) return json({ error: "empty" }, 400);

    const ip = req.headers.get("cf-connecting-ip") ?? "unknown";
    const hour = Math.floor(Date.now() / 3_600_000);
    const day = new Date(Date.now() + 9 * 3_600_000).toISOString().slice(0, 10);
    const ipKey = `rl:fb:ip:${(await sha(ip)).slice(0, 16)}:${hour}`;
    const dayKey = `rl:fb:day:${day}`;
    const [ipCount, dayCount] = await Promise.all([counter(env, ipKey), counter(env, dayKey)]);
    if (ipCount >= PER_IP_PER_HOUR || dayCount >= PER_DAY) return json({ error: "rate_limited" }, 429);

    const at = new Date().toISOString();
    const id = `${at.replace(/[-:.TZ]/g, "")}-${crypto.randomUUID().slice(0, 8)}`;
    const item = {
      id,
      at,
      message,
      contact: line(body.contact, 100) || undefined,
      platform: body.platform === "ios" ? "ios" : "android",
      version: line(body.version, 24),
      build: line(body.build, 16) || undefined,
      device: line(body.device, 80) || undefined,
      os: line(body.os, 40) || undefined,
      info: clip(body.info, MAX_INFO) || undefined,
      log: clip(body.log, MAX_LOG) || undefined,
    };
    await env.SUMMARIES.put(PREFIX + id, JSON.stringify(item), {
      expirationTtl: KEEP_SECONDS,
      metadata: { at, p: item.platform, v: item.version, m: message.slice(0, 60) },
    });
    ctx.waitUntil(
      Promise.all([
        env.SUMMARIES.put(ipKey, String(ipCount + 1), { expirationTtl: 3_700 }),
        env.SUMMARIES.put(dayKey, String(dayCount + 1), { expirationTtl: 26 * 3_600 }),
      ]),
    );
    return json({ ok: true, id });
  }

  if (!(await authorized(req, env))) return json({ error: "forbidden" }, 403);

  if (url.pathname === "/feedback" && req.method === "GET") {
    const names: string[] = [];
    let cursor: string | undefined;
    do {
      const page = await env.SUMMARIES.list({ prefix: PREFIX, cursor });
      names.push(...page.keys.map((k) => k.name));
      cursor = page.list_complete ? undefined : page.cursor;
    } while (cursor);
    // 키가 보낸 시각으로 시작해 이름순 = 시간순 — 최근 것부터 100개.
    const recent = names.sort().reverse().slice(0, 100);
    const items = (await Promise.all(recent.map((n) => env.SUMMARIES.get(n)))).filter(Boolean).map((raw) => JSON.parse(raw as string));
    return json({ items });
  }

  const del = url.pathname.match(/^\/feedback\/([0-9a-f-]+)$/);
  if (del && req.method === "DELETE") {
    await env.SUMMARIES.delete(PREFIX + del[1]);
    return json({ ok: true });
  }
  return json({ error: "not_found" }, 404);
}
