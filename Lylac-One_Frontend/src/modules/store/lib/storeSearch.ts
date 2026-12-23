// The store header's search box (customer frontend Phase 1, 1.1): suggestions from the
// store's autocomplete, recent searches kept per store on this device, and highlighting of the
// typed text. Nothing here is sent anywhere but the store's own search calls.

import { readRecentSearches, rememberSearch, RECENT_SEARCH_MAX } from "@/modules/search/lib/recentSearches";

/** Suggestions are asked for from this many typed characters. */
export const SUGGEST_MIN_CHARS = 2;
/** The autocomplete API ignores `count` and answers up to 15 names; the box shows the first 6. */
export const SUGGESTION_LIMIT = 6;

/** One device key per store, so a store page never shows another store's searches. */
export function recentSearchesKey(storeCode: string): string {
  return `lylac-recent-searches:${storeCode.toUpperCase()}`;
}

export { readRecentSearches, rememberSearch, RECENT_SEARCH_MAX };

/** The suggestions to show: trimmed, each name once (ignoring case), at most SUGGESTION_LIMIT. */
export function suggestionList(values: unknown): string[] {
  if (!Array.isArray(values)) return [];
  const seen = new Set<string>();
  const out: string[] = [];
  for (const value of values) {
    if (typeof value !== "string") continue;
    const clean = value.trim().replace(/\s+/g, " ");
    if (!clean || seen.has(clean.toLowerCase())) continue;
    seen.add(clean.toLowerCase());
    out.push(clean);
    if (out.length === SUGGESTION_LIMIT) break;
  }
  return out;
}

export interface TextPart {
  text: string;
  match: boolean;
}

/**
 * Splits a name into plain and matching parts for highlighting, ignoring case. The parts are
 * rendered as text, never as HTML, so a typed `<b>` or `%` stays plain text.
 */
export function highlightParts(text: string, query: string): TextPart[] {
  const needle = query.trim().toLowerCase();
  if (!needle) return [{ text, match: false }];
  const parts: TextPart[] = [];
  const lower = text.toLowerCase();
  let from = 0;
  for (let at = lower.indexOf(needle); at !== -1; at = lower.indexOf(needle, from)) {
    if (at > from) parts.push({ text: text.slice(from, at), match: false });
    parts.push({ text: text.slice(at, at + needle.length), match: true });
    from = at + needle.length;
  }
  if (from < text.length) parts.push({ text: text.slice(from), match: false });
  return parts;
}

/** The next active option for an arrow key; -1 means none (the text box itself). */
export function moveActive(current: number, count: number, key: "ArrowDown" | "ArrowUp"): number {
  if (count === 0) return -1;
  if (key === "ArrowDown") return current + 1 >= count ? 0 : current + 1;
  return current <= 0 ? count - 1 : current - 1;
}
