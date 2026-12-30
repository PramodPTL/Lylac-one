// Shares the Lylac-One running on this computer through two Cloudflare quick tunnels (no account needed):
// one link for the shop, one for the admin. The API is reached through both and gets no link of its own.
// Only the e-mail addresses you name can open the links; Cloudflare sends them a one-time code.
//
//   1. Start PostgreSQL and the backend as usual (port 8080).
//   2. From the Lylac-One folder:  node share-demo.mjs --allow uncle@example.com,you@example.com
//   3. Ctrl+C ends the demo and closes both links. New links are made on every start.
//
// Add --skip-build to reuse the last build when the code has not changed.
import { spawn, spawnSync } from "node:child_process";
import { createReadStream, existsSync, statSync } from "node:fs";
import { createServer, request } from "node:http";
import { dirname, extname, join, normalize, sep } from "node:path";
import { fileURLToPath } from "node:url";
import { gzipSync } from "node:zlib";

const ROOT = dirname(fileURLToPath(import.meta.url));
const SHOP = join(ROOT, "Lylac-One_Frontend");
const ADMIN = join(ROOT, "Lylac-one-admin-web");
const DIST = join(ADMIN, "dist");
const API_PORT = 8080, NEXT_PORT = 3100, SHOP_PORT = 8091, ADMIN_PORT = 8092;
// The storefront is built with this address; it is swapped for the public link on the way out.
const LOCAL_SHOP = `http://localhost:${SHOP_PORT}`;
const LOCAL_API = `http://localhost:${API_PORT}`;
const CLOUDFLARED = process.env.CLOUDFLARED || "cloudflared";
const MIN_CLOUDFLARED = [2026, 9, 3];

const children = [];
let closing = false;
function stop(message) {
  if (closing) return;
  closing = true;
  if (message) console.error(`\n${message}`);
  children.forEach((c) => c.kill());
  process.exit(message ? 1 : 0);
}
process.on("SIGINT", () => stop());
process.on("SIGTERM", () => stop());

const args = process.argv.slice(2);
const allowed = (args[args.indexOf("--allow") + 1] || "").split(",").map((s) => s.trim()).filter(Boolean);
if (!args.includes("--allow") || !allowed.length || !allowed.every((m) => /^[^\s@*"']+@[^\s@*"']+\.[a-z]{2,}$/i.test(m))) {
  stop("Say who may open the demo:  node share-demo.mjs --allow uncle@example.com,you@example.com");
}

const version = (spawnSync(CLOUDFLARED, ["--version"], { encoding: "utf8" }).stdout || "").match(/(\d+)\.(\d+)\.(\d+)/);
if (!version) stop("cloudflared is not installed. On Windows:  winget install --id Cloudflare.cloudflared  then open a new terminal.");
const found = version.slice(1).map(Number);
const difference = found.map((n, i) => n - MIN_CLOUDFLARED[i]).find((d) => d !== 0) ?? 0;
if (difference < 0) stop(`cloudflared ${version[0]} is too old for e-mail protection. Update it:  winget upgrade --id Cloudflare.cloudflared`);

async function answers(url) {
  try {
    return (await fetch(url, { signal: AbortSignal.timeout(5000) })).ok;
  } catch {
    return false;
  }
}
if (!(await answers(`${LOCAL_API}/actuator/health/liveness`))) {
  stop(`The backend does not answer on port ${API_PORT}. Start it as usual, then run this again.`);
}

function run(label, folder, command, env = {}) {
  console.log(`\n${label}...`);
  const r = spawnSync(command, { cwd: folder, shell: true, stdio: "inherit", env: { ...process.env, ...env } });
  if (r.status !== 0) stop(`${label} failed; see the messages above.`);
}
for (const folder of [SHOP, ADMIN]) {
  if (!existsSync(join(folder, "node_modules"))) run("Installing packages", folder, "npm ci");
}
const shopEnv = { NEXT_PUBLIC_API_URL: LOCAL_SHOP, NEXT_PUBLIC_STORE_CODE: process.env.NEXT_PUBLIC_STORE_CODE || "DEFAULT",
  NEXT_PUBLIC_SITE_URL: "", NEXT_PUBLIC_SESSION_COOKIE: "" };
if (!args.includes("--skip-build")) {
  run("Building the shop", SHOP, "npm run build", shopEnv);
  run("Building the admin", ADMIN, "npm run build");
}

const TYPES = { ".js": "text/javascript", ".css": "text/css", ".html": "text/html", ".json": "application/json", ".svg": "image/svg+xml",
  ".png": "image/png", ".jpg": "image/jpeg", ".ico": "image/x-icon", ".woff": "font/woff", ".woff2": "font/woff2", ".ttf": "font/ttf" };
const isApi = (path) => /^\/(api|static)\//.test(path) || path === "/actuator/health/liveness";
/** The address the visitor typed: the tunnel's public link, or this computer for the shop's own calls. */
const originOf = (req) => (/^(localhost|127\.)/.test(req.headers.host || "") ? `http://${req.headers.host}` : `https://${req.headers.host}`);

/** Passes a request on. Text answers get local addresses replaced by the visitor's own link. */
function forward(req, res, port, path = req.url) {
  const origin = originOf(req);
  const swap = (s) => s.replaceAll(LOCAL_SHOP, origin).replaceAll(LOCAL_API, origin);
  const headers = { ...req.headers, "accept-encoding": "identity" };
  // same-site calls carry the public address, which the API does not have on its list of other sites
  if (headers.origin === origin) delete headers.origin;
  const up = request({ host: "127.0.0.1", port, method: req.method, path, headers }, (r) => {
    const out = { ...r.headers };
    for (const [name, value] of Object.entries(out)) if (typeof value === "string") out[name] = swap(value);
    delete out["transfer-encoding"];
    delete out.connection;
    if (!/text|json|javascript|xml/.test(r.headers["content-type"] || "") || req.method === "HEAD") {
      res.writeHead(r.statusCode, out);
      r.pipe(res);
      return;
    }
    const parts = [];
    r.on("data", (d) => parts.push(d));
    r.on("end", () => {
      let body = Buffer.from(swap(Buffer.concat(parts).toString("utf8")));
      if (body.length > 1024 && /gzip/.test(req.headers["accept-encoding"] || "")) {
        body = gzipSync(body);
        out["content-encoding"] = "gzip";
      }
      if (r.statusCode !== 204 && r.statusCode !== 304) out["content-length"] = body.length;
      res.writeHead(r.statusCode, out);
      res.end(body);
    });
    r.on("error", () => res.destroy());
  });
  up.on("error", () => {
    if (!res.headersSent) res.writeHead(502, { "content-type": "text/plain" });
    res.end("This part of the demo is not running.");
  });
  req.pipe(up);
}

function shop(req, res) {
  const url = new URL(req.url, "http://x");
  if (isApi(url.pathname)) return forward(req, res, API_PORT);
  // store pictures come straight from the backend: Next.js refuses to resize pictures from a local address
  if (url.pathname === "/_next/image") {
    let picture = null;
    try {
      picture = new URL(url.searchParams.get("url"));
    } catch { /* a path of the shop itself */ }
    if (picture && [originOf(req), LOCAL_SHOP, LOCAL_API].includes(picture.origin) && picture.pathname.startsWith("/static/")) {
      return forward(req, res, API_PORT, picture.pathname + picture.search);
    }
  }
  forward(req, res, NEXT_PORT);
}

function admin(req, res) {
  let path;
  try {
    path = decodeURIComponent(new URL(req.url, "http://x").pathname);
  } catch {
    res.writeHead(400).end();
    return;
  }
  if (isApi(path)) return forward(req, res, API_PORT);
  if (path === "/assets/env.js") {
    res.writeHead(200, { "content-type": "text/javascript", "cache-control": "no-store" });
    res.end('window.env={APP_BASE_URL:location.origin+"/api",APP_SHIPPING_URL:location.origin+"/api",APP_MAP_API_KEY:"",APP_DEFAULT_LANGUAGE:"en"};');
    return;
  }
  let file = normalize(join(DIST, path));
  if (!file.startsWith(DIST + sep) || !existsSync(file) || statSync(file).isDirectory()) file = join(DIST, "index.html");
  res.writeHead(200, { "content-type": TYPES[extname(file).toLowerCase()] || "application/octet-stream" });
  createReadStream(file).pipe(res);
}

const listen = (handler, port) => new Promise((ok) => createServer(handler).once("error", (e) =>
  stop(`Port ${port} is in use (${e.code}). Close the other program and run this again.`)).listen(port, "127.0.0.1", ok));

function child(name, command, commandArgs, options = {}) {
  const c = spawn(command, commandArgs, { stdio: ["ignore", "pipe", "pipe"], ...options });
  children.push(c);
  let log = "";
  for (const stream of [c.stdout, c.stderr]) stream.on("data", (d) => {
    log = (log + d).slice(-4000);
    c.emit("text", log);
  });
  c.on("error", (e) => stop(`${name} could not start: ${e.message}`));
  c.on("exit", () => stop(`${name} stopped:\n${log}`));
  return c;
}

console.log("\nStarting the shop...");
child("The shop", process.execPath, [join(SHOP, "node_modules", "next", "dist", "bin", "next"), "start", "-H", "127.0.0.1", "-p", String(NEXT_PORT)],
  { cwd: SHOP, env: { ...process.env, ...shopEnv } });
await listen(shop, SHOP_PORT);
await listen(admin, ADMIN_PORT);
for (let i = 0; !(await answers(LOCAL_SHOP)); i++) {
  if (i > 60) stop("The shop did not start within a minute.");
  await new Promise((ok) => setTimeout(ok, 1000));
}

function tunnel(name, port) {
  return new Promise((ok) => {
    const c = child(`The ${name} link`, CLOUDFLARED, ["tunnel", "--url", `http://localhost:${port}`, ...allowed.flatMap((m) => ["--allowed-mail", m])]);
    const timer = setTimeout(() => stop(`Cloudflare gave no ${name} link within a minute. Check the internet connection.`), 60000);
    c.on("text", (log) => {
      const link = log.match(/https:\/\/(?!api\.)[a-z0-9-]+\.trycloudflare\.com/);
      if (link) {
        clearTimeout(timer);
        ok(link[0]);
      }
    });
  });
}
const [shopLink, adminLink] = [await tunnel("shop", SHOP_PORT), await tunnel("admin", ADMIN_PORT)];

// The super admin is admin@lylac-one.com on a new database, admin@shopizer.com on one made before the rebrand.
const opensWithDefaultPassword = (username) => fetch(`${LOCAL_API}/api/v1/private/login`, { method: "POST", headers: { "content-type": "application/json" },
  body: JSON.stringify({ username, password: "password" }) }).then((r) => r.ok, () => false);
let defaultLogin = null;
for (const email of ["admin@lylac-one.com", "admin@shopizer.com"]) if (!defaultLogin && (await opensWithDefaultPassword(email))) defaultLogin = email;

console.log(`
------------------------------------------------------------
 Lylac-One is live for: ${allowed.join(", ")}

   Shop:   ${shopLink}/<store-slug>
   Admin:  ${adminLink}

 Cloudflare asks for the e-mail address and sends a code to it.
 Keep this window open and the computer awake. Ctrl+C ends it.
------------------------------------------------------------`);
if (defaultLogin) console.log(`\nWARNING: ${defaultLogin} still has the default password. Change it, and give your guest a pharmacy login instead.`);
