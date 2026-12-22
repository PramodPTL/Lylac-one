// Small test harness for the live API probe (QA/api-probe). Local backend only.
export const API = process.env.API_URL || "http://localhost:8080";
if (!/^http:\/\/(localhost|127\.0\.0\.1):/.test(API)) throw new Error("The probe is for a local test backend only");

export async function call(method, path, { token, body, headers = {}, raw, form } = {}) {
  const h = { ...headers };
  if (token) h.Authorization = `Bearer ${token}`;
  let payload;
  if (form) payload = form;
  else if (raw !== undefined) { payload = raw; h["Content-Type"] ??= "application/json"; }
  else if (body !== undefined) { payload = typeof body === "string" ? body : JSON.stringify(body); h["Content-Type"] ??= "application/json"; }
  const res = await fetch(API + path, { method, headers: h, body: payload });
  const text = await res.text();
  let json = null;
  try { json = JSON.parse(text); } catch { /* not json */ }
  return { status: res.status, json, text, headers: res.headers };
}

export const results = [];
let current = "";
export function phase(name) { current = name; }

/** Runs one test case. fn returns {ok, actual} or throws. */
export async function test(id, scenario, expected, fn) {
  const r = { id, phase: current, scenario, expected, actual: "", status: "NOT TESTED" };
  try {
    const out = await fn();
    r.actual = out.actual ?? "";
    r.status = out.status ?? (out.ok ? "PASSED" : "FAILED");
  } catch (e) {
    r.status = "FAILED";
    r.actual = `error: ${e.message}`.slice(0, 400);
  }
  results.push(r);
  const mark = { PASSED: "✓", FAILED: "✗", BLOCKED: "!", "NOT IMPLEMENTED": "-" }[r.status] || "?";
  console.log(`${mark} ${id} ${scenario} -> ${r.status}${r.status !== "PASSED" ? " | " + r.actual : ""}`);
  return r;
}

export const is = (res, ...codes) => ({ ok: codes.includes(res.status), actual: `HTTP ${res.status} ${(res.text || "").slice(0, 160)}` });
export const refused = (res) => ({ ok: res.status >= 400 && res.status < 500, actual: `HTTP ${res.status} ${(res.text || "").slice(0, 160)}` });
export const notImplemented = (why) => ({ status: "NOT IMPLEMENTED", actual: why });
export const blocked = (why) => ({ status: "BLOCKED", actual: why });
export const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
