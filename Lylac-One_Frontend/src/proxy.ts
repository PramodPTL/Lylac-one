import { NextResponse, type NextRequest } from "next/server";
import { contentSecurityPolicy, createNonce } from "@/config/securityHeaders";
import { movedScreenUrl } from "@/lib/appNav";
import { replacedScreenPath } from "@/modules/brand/lib/oldScreens";

/**
 * Lylac-One: sets the Content Security Policy with a fresh nonce on every page response
 * (plan module 1.4). Next.js reads the policy from the request headers while rendering and
 * puts the nonce on its own inline scripts, which is why the root layout renders per request.
 */
export async function proxy(request: NextRequest) {
  // Old links to the hidden help, contact, about, terms and privacy screens open the real pages, and
  // old links to the categories and the account their own addresses.
  if (request.nextUrl.pathname === "/") {
    const page = replacedScreenPath(request.nextUrl.searchParams) ?? movedScreenUrl(request.nextUrl.searchParams);
    if (page) return NextResponse.redirect(new URL(page, request.url), 308);
  }

  // Same fallback as src/lib/api.ts, kept here so the proxy does not load the API client.
  const apiUrl = process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080";
  const policy = contentSecurityPolicy({
    nonce: createNonce(),
    apiUrl,
    dev: process.env.NODE_ENV === "development",
  });

  const requestHeaders = new Headers(request.headers);
  requestHeaders.set("Content-Security-Policy", policy);

  // Storefront plan R5: a store's article pages render inside the store's loading screen, so a
  // "not found" from the page itself can only arrive after the 200 has been sent. While articles
  // are switched off, answer those addresses here with the site's real 404 page instead.
  const response =
    STORE_ARTICLES.test(request.nextUrl.pathname) && !(await articlesOn(apiUrl))
      ? NextResponse.rewrite(new URL(NOT_FOUND_PATH, request.url), { request: { headers: requestHeaders } })
      : NextResponse.next({ request: { headers: requestHeaders } });
  response.headers.set("Content-Security-Policy", policy);
  return response;
}

// /<store slug>/articles and anything under it.
const STORE_ARTICLES = /^\/[^/]+\/articles(?:\/|$)/;
// No page lives here, so a rewrite to it renders the site's not-found page with status 404.
const NOT_FOUND_PATH = "/_lylac/not-found";
// The switch is read at most every 30 seconds, and only for those addresses.
const FEATURES_TTL_MS = 30_000;
let articlesSwitch: { on: boolean; readAt: number } | null = null;

async function articlesOn(apiUrl: string): Promise<boolean> {
  if (articlesSwitch && Date.now() - articlesSwitch.readAt < FEATURES_TTL_MS) return articlesSwitch.on;
  try {
    const response = await fetch(`${apiUrl}/api/v1/storefront/features`, { cache: "no-store" });
    if (!response.ok) return true; // let the page decide; it checks the switch itself
    const features = (await response.json()) as { articles?: unknown };
    articlesSwitch = { on: features.articles === true, readAt: Date.now() };
    return articlesSwitch.on;
  } catch {
    return true; // the backend is unreachable: the page reports that itself
  }
}

export const config = {
  matcher: [
    {
      // Pages only: static files and image optimisation need no policy.
      source: "/((?!api|_next/static|_next/image|favicon.ico).*)",
      missing: [
        { type: "header", key: "next-router-prefetch" },
        { type: "header", key: "purpose", value: "prefetch" },
      ],
    },
  ],
};
