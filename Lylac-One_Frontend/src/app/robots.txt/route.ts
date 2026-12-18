import { robotsTxt, siteOrigin } from "@/lib/sitemap";

// robots.txt (plan module 7.5): carts, checkouts and accounts stay out of search results.
export function GET(request: Request) {
  return new Response(robotsTxt(siteOrigin(request.url)), {
    headers: { "Content-Type": "text/plain; charset=utf-8", "Cache-Control": "public, max-age=3600" },
  });
}
