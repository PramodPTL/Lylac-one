import type { SitemapEntry } from "@/lib/sitemap";
import { featureHref, liveFeatureGroups } from "../content/features";
import { HELP_TOPICS } from "../content/help/articles";
import { BRAND_PAGES } from "./brandPaths";
import { helpHref } from "./helpPaths";

const helpPages = () => HELP_TOPICS.flatMap((topic) => [helpHref(topic.slug), ...topic.articles.map((article) => helpHref(topic.slug, article.slug))]);

/** Pages that search engines may list; an account page is private. */
export function brandSitemapEntries(pages: Record<string, { path: string; ready: boolean }> = BRAND_PAGES): SitemapEntry[] {
  return [
    { path: "/", changeFrequency: "daily", priority: 1 },
    ...Object.values(pages)
      .filter((page) => page.ready && page.path !== BRAND_PAGES.account.path)
      .map((page): SitemapEntry => ({ path: page.path, changeFrequency: "monthly", priority: page.path.startsWith("/legal/") ? 0.3 : 0.7 })),
    ...(pages.features?.ready ? liveFeatureGroups() : []).map((group): SitemapEntry => ({ path: featureHref(group.id), changeFrequency: "monthly", priority: 0.6 })),
    ...(pages.help?.ready ? helpPages() : []).map((path): SitemapEntry => ({ path, changeFrequency: "monthly", priority: 0.5 })),
  ];
}
