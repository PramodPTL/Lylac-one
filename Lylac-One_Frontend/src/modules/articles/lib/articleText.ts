import type { ArticleBlock } from "@/types/api";
import { english, type Translate } from "@/i18n/translate";

/** "Reviewed 3 March 2026", in Indian English, from an ISO date; empty when there is none. */
export function articleDate(iso?: string | null, t: Translate = english): string {
  if (!iso) return "";
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return "";
  return date.toLocaleDateString(t.locale, { day: "numeric", month: "long", year: "numeric", timeZone: "Asia/Kolkata" });
}

export function readingTime(minutes: number, t: Translate = english): string {
  const value = Math.max(1, Math.round(minutes || 1));
  return t("{minutes} min read", { minutes: value });
}

/** Blocks the page knows how to draw; anything else is left out rather than guessed at. */
export function knownBlocks(blocks: unknown): ArticleBlock[] {
  if (!Array.isArray(blocks)) return [];
  return blocks.filter((block): block is ArticleBlock => {
    if (!block || typeof block !== "object") return false;
    const b = block as Record<string, unknown>;
    switch (b.type) {
      case "HEADING":
      case "PARAGRAPH":
      case "CALLOUT":
        return typeof b.text === "string" && b.text.trim() !== "";
      case "LIST":
        return Array.isArray(b.items) && b.items.some((item) => typeof item === "string" && item.trim() !== "");
      case "IMAGE":
        return typeof b.src === "string" && b.src.startsWith("/static/") && typeof b.alt === "string";
      default:
        return false;
    }
  });
}

/** The page's description for search: the article's own, else its summary, cut at 160 characters. */
export function articleDescription(metaDescription?: string | null, summary?: string | null): string {
  const text = (metaDescription || summary || "").trim();
  return text.length > 160 ? `${text.slice(0, 157).trimEnd()}...` : text;
}
