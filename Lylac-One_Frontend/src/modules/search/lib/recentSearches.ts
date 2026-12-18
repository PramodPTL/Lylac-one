// The visitor's own recent searches, kept in this browser (plan module 7.1 replaced the
// built-in sample list). Newest first, each term once, at most RECENT_SEARCH_MAX.

export const RECENT_SEARCHES_KEY = "lylac-recent-searches";
export const RECENT_SEARCH_MAX = 6;

export function readRecentSearches(value: unknown): string[] {
  if (!Array.isArray(value)) return [];
  return value.filter((term): term is string => typeof term === "string" && term.trim() !== "").slice(0, RECENT_SEARCH_MAX);
}

export function rememberSearch(list: unknown, term: string): string[] {
  const clean = term.trim().replace(/\s+/g, " ");
  const current = readRecentSearches(list);
  if (!clean) return current;
  const rest = current.filter((existing) => existing.toLowerCase() !== clean.toLowerCase());
  return [clean, ...rest].slice(0, RECENT_SEARCH_MAX);
}
