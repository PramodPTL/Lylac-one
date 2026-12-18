import { NextResponse, type NextRequest } from "next/server";
import { contentSecurityPolicy, createNonce } from "@/config/securityHeaders";

/**
 * Lylac-One: sets the Content Security Policy with a fresh nonce on every page response
 * (plan module 1.4). Next.js reads the policy from the request headers while rendering and
 * puts the nonce on its own inline scripts, which is why the root layout renders per request.
 */
export function proxy(request: NextRequest) {
  const policy = contentSecurityPolicy({
    nonce: createNonce(),
    // Same fallback as src/lib/api.ts, kept here so the proxy does not load the API client.
    apiUrl: process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080",
    dev: process.env.NODE_ENV === "development",
  });

  const requestHeaders = new Headers(request.headers);
  requestHeaders.set("Content-Security-Policy", policy);

  const response = NextResponse.next({ request: { headers: requestHeaders } });
  response.headers.set("Content-Security-Policy", policy);
  return response;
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
