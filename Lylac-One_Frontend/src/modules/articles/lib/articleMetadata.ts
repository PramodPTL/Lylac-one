import type { Metadata } from "next";
import type { ReadableArticle } from "@/types/api";
import { articleDescription } from "./articleText";

/** An article's metadata: its own title and summary, and /health/<slug> as the one canonical address. */
export function articleMetadata(article: ReadableArticle, origin: string): Metadata {
  return {
    title: `${article.metaTitle || article.title} | Lylac-One`,
    description: articleDescription(article.metaDescription, article.summary),
    alternates: { canonical: origin + article.canonicalPath },
  };
}
