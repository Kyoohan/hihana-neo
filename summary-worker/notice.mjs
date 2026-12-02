#!/usr/bin/env node
/*
 * 앱 공지 팝업 올리기·내리기 — 요약 서버의 PUT·DELETE /notice 를 부릅니다(2026-12-02: wrangler kv 로 KV 에 직접 쓰던 것을 바꿈 —
 * 서버가 칸을 검사하고 id·기본 버튼 글자를 붙이므로 관리자 앱과 같은 규칙으로 저장되고, wrangler 로그인 없이 토큰만 있으면 됩니다).
 * 토큰은 ~/.hihana/admin_token (서버 FEEDBACK_TOKEN 과 같은 값).
 * 앱(RemoteNotice)은 실행·복귀 때(15분에 한 번까지) /notice 를 읽어 처음 보는 공지면 띄우고, 닫으면 그 공지는 다시 띄우지 않습니다.
 * 새로 올리면 새 id 라 다시 뜹니다. 공지는 한 번에 하나 — 올리면 지금 것을 바꿔 끼웁니다. 서버 캐시 때문에 1분 안팎으로 퍼집니다.
 *
 *   node notice.mjs "제목" "본문"                          모두에게
 *   node notice.mjs "제목" "본문" --to dev                 dev 빌드에만 (먼저 내 폰에서 확인할 때)
 *   node notice.mjs "제목" "본문" --to dev | public        개발 빌드만 / 일반 사용자만
 *   node notice.mjs "제목" "본문" --os android | ios       한쪽 OS 에만 (15.x 이하 앱은 이 칸을 몰라 양쪽에 띄움)
 *   node notice.mjs "제목" "본문" --below 16.0             16.0 보다 낮은 버전의 앱에만(업데이트 안내용 — 15.1 이후 앱이 거릅니다)
 *   node notice.mjs "제목" "본문" --until 2026-12-20       그날까지 (다음 날부터 안 띄움)
 *   node notice.mjs "제목" "본문" --action update [--button "업데이트"]
 *                                                           버튼이 앱 안 업데이트를 엶 (15.x 이하 앱은 버튼 없이 글만)
 *   node notice.mjs "제목" "본문" --link https://… [--button "열기"]
 *   node notice.mjs "제목" "본문" --urgent                 경고 색 제목, 바깥을 눌러 닫히지 않음
 *   node notice.mjs "제목" "본문" --repeat                 닫아도 다음 날 다시(조건이 맞는 동안)
 *   node notice.mjs "제목" "본문" --push                   앱을 열지 않아도 백그라운드 확인 때 알림으로
 *   node notice.mjs --show                                  지금 걸린 공지 보기 (서버 캐시로 1분쯤 늦을 수 있음)
 *   node notice.mjs --clear                                 내리기
 *
 * 값을 받는 옵션은 "--to dev" 와 "--to=dev" 둘 다 됩니다. --urgent·--repeat·--push 는 값 없이 씁니다.
 * 본문 줄바꿈은 \n 으로 적습니다. 15.x 이하 앱은 urgent·repeat·push 를 몰라 보통 공지처럼 한 번 띄웁니다.
 */
import { readFileSync } from "node:fs";
import { homedir } from "node:os";
import { join } from "node:path";

const ENDPOINT = "https://hihana-summary.kyoohan0711ultra.workers.dev/notice";
const TOKEN_PATH = join(homedir(), ".hihana", "admin_token");
const VALUE_FLAGS = ["to", "os", "below", "until", "action", "link", "button"];
const BOOL_FLAGS = ["urgent", "repeat", "push"];
const USAGE = `사용법: node notice.mjs "제목" "본문" [--os android|ios] [--to dev|public] [--below 16.0] [--until YYYY-MM-DD]
                     [--action update | --link https://…] [--button 글자] [--urgent] [--repeat] [--push]
       node notice.mjs --show | --clear`;

// 서버 오류 코드(noticeAdmin)를 사람 말로 — 관리자 앱(NoticeAdmin.kt)과 같은 문구.
const REASONS = {
  forbidden: "서버가 토큰을 받지 않습니다. 요약 서버의 FEEDBACK_TOKEN 이 ~/.hihana/admin_token 과 같은지 보세요.",
  bad_json: "보낸 내용을 서버가 읽지 못했습니다.",
  title: "제목이 비어 있습니다.",
  os: "--os 는 android, ios 중 하나",
  to: "--to 는 dev, public 중 하나",
  below: "--below 는 16.0 같은 버전 숫자",
  until: "--until 은 YYYY-MM-DD",
  action: "--action 은 update 만",
  link: "--link 는 https:// 로 시작해야 합니다",
};

function fail(message, code = 2) {
  console.error(message);
  process.exit(code);
}

function token() {
  try {
    const t = readFileSync(TOKEN_PATH, "utf8").trim();
    if (t) return t;
  } catch {}
  fail(`토큰이 없습니다: ${TOKEN_PATH} — 서버의 FEEDBACK_TOKEN 과 같은 값을 넣어 두세요.`);
}

async function call(method, body) {
  const headers = { "x-app": "hihana-neo", "user-agent": "hihana-notice-cli" };
  // GET 에는 토큰도 x-install 도 붙이지 않습니다 — x-install 이 있으면 서버가 '오늘 쓴 사람'으로 셉니다.
  if (method !== "GET") headers.authorization = `Bearer ${token()}`;
  if (body !== undefined) headers["content-type"] = "application/json; charset=utf-8";
  let res;
  try {
    res = await fetch(ENDPOINT, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  } catch (e) {
    fail(`서버에 닿지 못했습니다: ${e.message}`, 1);
  }
  const text = await res.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch {}
  return { status: res.status, data, text };
}

function rejected({ status, data, text }) {
  const err = data?.error;
  fail(`서버가 받지 않았습니다 (${status}): ${REASONS[err] ?? err ?? text.slice(0, 200)}`, 1);
}

const argv = process.argv.slice(2);

if (argv[0] === "--show") {
  const r = await call("GET");
  if (r.status === 204) console.log("걸린 공지 없음");
  else if (r.status === 200) console.log(JSON.stringify(r.data ?? r.text, null, 2));
  else rejected(r);
  process.exit(0);
}

if (argv[0] === "--clear") {
  const r = await call("DELETE");
  if (r.status !== 200) rejected(r);
  // 공지 쓰기가 없는 예전 서버는 DELETE 에도 지금 공지를 돌려줍니다 — {ok:true} 가 아니면 내려가지 않은 것.
  if (r.data?.ok !== true) fail("서버가 예전 판이라 내려가지 않았습니다. 요약 서버를 배포하세요 (npx wrangler deploy).", 1);
  console.log("내렸습니다. 1분 안팎으로 더는 새로 뜨지 않습니다.");
  process.exit(0);
}

// 옵션 읽기 — 예전에는 모든 --옵션 뒤에 값이 있어야 했는데, 값 없는 켜기 옵션(--urgent 등)이 생겨 둘을 나눕니다(2026-12-02).
const positional = [];
const opts = {};
for (let i = 0; i < argv.length; i++) {
  const a = argv[i];
  if (!a.startsWith("--")) { positional.push(a); continue; }
  const eq = a.indexOf("=");
  const name = a.slice(2, eq < 0 ? undefined : eq);
  if (BOOL_FLAGS.includes(name)) {
    if (eq >= 0) fail(`--${name} 는 값 없이 씁니다`);
    opts[name] = true;
  } else if (VALUE_FLAGS.includes(name)) {
    if (eq >= 0) opts[name] = a.slice(eq + 1);
    else if (i + 1 >= argv.length || argv[i + 1].startsWith("--")) fail(`--${name} 뒤에 값이 없습니다`);
    else opts[name] = argv[++i];
  } else if (name === "show" || name === "clear") {
    fail(`--${name} 은 혼자 씁니다\n${USAGE}`);
  } else fail(`모르는 옵션: --${name}\n${USAGE}`);
}
if (positional.length > 2) fail(`제목·본문 말고 남는 글이 있습니다: ${positional.slice(2).join(" ")} (띄어쓰기가 있으면 따옴표로 묶으세요)`);

const [rawTitle, rawBody = ""] = positional;
const title = (rawTitle ?? "").trim();
const body = rawBody.replace(/\\n/g, "\n").trim();
if (!title) fail(USAGE);

// 서버(noticeAdmin)와 같은 검사 — 서버가 조용히 잘라 내거나 버리는 것(길이, action 과 함께 쓴 link)은 여기서 미리 막습니다.
if (title.length > 80) fail(`제목은 80자까지입니다 (지금 ${title.length}자)`);
if (body.length > 1200) fail(`본문은 1200자까지입니다 (지금 ${body.length}자)`);
if (opts.os && !["android", "ios"].includes(opts.os)) fail(REASONS.os);
if (opts.to && !["dev", "public"].includes(opts.to)) fail(REASONS.to);
if (opts.below && !/^\d+(\.\d+)*$/.test(opts.below)) fail(REASONS.below);
if (opts.until) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(opts.until) || Number.isNaN(Date.parse(opts.until))) fail(REASONS.until);
  // 앱은 마감일 당일까지 띄웁니다 — 한국 날짜로 오늘보다 앞이면 아무에게도 뜨지 않습니다.
  const todayKst = new Date(Date.now() + 9 * 3_600_000).toISOString().slice(0, 10);
  if (opts.until < todayKst) fail(`--until ${opts.until} 은 오늘(${todayKst})보다 앞이라 아무에게도 뜨지 않습니다`);
}
if (opts.action && opts.action !== "update") fail(REASONS.action);
if (opts.action && opts.link) fail("--action update 와 --link 는 함께 쓸 수 없습니다 (서버가 link 를 버립니다)");
if (opts.link && (!opts.link.startsWith("https://") || opts.link.length > 500)) fail(REASONS.link + " (500자까지)");
if (opts.button !== undefined && !opts.link && !opts.action) fail("--button 은 --link 나 --action update 와 함께");
if (opts.button && opts.button.trim().length > 20) fail("--button 글자는 20자까지");

const notice = {
  title,
  body,
  ...(opts.os ? { os: opts.os } : {}),
  ...(opts.to ? { to: opts.to } : {}),
  ...(opts.below ? { below: opts.below } : {}),
  ...(opts.until ? { until: opts.until } : {}),
  ...(opts.action ? { action: opts.action } : {}),
  ...(opts.link ? { link: opts.link } : {}),
  ...(opts.button ? { button: opts.button.trim() } : {}),
  ...(opts.urgent ? { urgent: true } : {}),
  ...(opts.repeat ? { repeat: true } : {}),
  ...(opts.push ? { push: true } : {}),
};

const r = await call("PUT", notice);
if (r.status !== 200) rejected(r);
// 예전 서버는 PUT 에도 지금 공지를 그대로 돌려줍니다 — 제목이 다르면 올라가지 않은 것.
if (!r.data?.id || r.data.title !== title) fail("서버가 예전 판이라 올라가지 않았습니다. 요약 서버를 배포하세요 (npx wrangler deploy).", 1);
console.log("올렸습니다 — 서버에 저장된 공지:");
console.log(JSON.stringify(r.data, null, 2));
