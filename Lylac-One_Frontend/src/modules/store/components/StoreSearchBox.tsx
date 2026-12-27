"use client";

import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Search } from "lucide-react";
import { Input } from "@/components/ui/input";
import { useDebouncedValue } from "@/shared/hooks/useDebouncedValue";
import { autocomplete } from "@/modules/medicine/services/medicine.service";
import { highlightParts, moveActive, suggestionList, SUGGEST_MIN_CHARS } from "../lib/storeSearch";
import { useT } from "@/i18n/LanguageProvider";

interface Option {
  id: string;
  term: string;
  group: "recent" | "popular" | "suggestions" | "categories" | "brands" | "all";
  /** A category or brand opens its own page instead of a search. */
  href?: string;
}

/** What the store adds to its search box (storefront plan §8.5). */
export interface SearchExtras {
  /** The store's own suggested terms (its SEARCH_TERMS section), shown before typing. */
  popular: string[];
  categories: { name: string; href: string }[];
  brands: { name: string; href: string }[];
  onOpen: (href: string) => void;
}

const MATCHES_PER_KIND = 3;

/** Up to three names that contain the typed text, case and accents aside. */
export function nameMatches<T extends { name: string }>(items: T[], typed: string, limit = MATCHES_PER_KIND): T[] {
  const fold = (value: string) => value.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();
  const needle = fold(typed.trim());
  if (!needle) return [];
  return items.filter((item) => fold(item.name).includes(needle)).slice(0, limit);
}

// The store header's search field as a WAI-ARIA combobox (customer frontend Phase 1, 1.1).
// Empty and focused, it lists this store's recent searches; from 2 characters, suggestions from
// the store's autocomplete, plus "See all results". Arrow keys move through the options, Enter
// picks the active one (or searches for the text), Escape closes the list. Matching products
// still show in the results panel under the header as the shopper types.
export function StoreSearchBox({
  storeCode,
  idPrefix,
  label,
  placeholder,
  query,
  onQueryChange,
  onSearch,
  recent,
  primary,
  className,
  extras,
}: {
  storeCode: string;
  /** Unique per box: the header renders one for wide screens and one for phones. */
  idPrefix: string;
  label: string;
  placeholder: string;
  query: string;
  onQueryChange: (query: string) => void;
  /** Opens the store's search page for a term (the parent records it as a recent search). */
  onSearch: (term: string) => void;
  recent: string[];
  primary?: string;
  className?: string;
  extras?: SearchExtras;
}) {
  const t = useT();
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(-1);
  const typed = query.trim();
  const term = useDebouncedValue(typed, 300);
  const suggest = useQuery({
    queryKey: ["store-autocomplete", storeCode, term],
    queryFn: () => autocomplete(term, storeCode),
    enabled: open && term.length >= SUGGEST_MIN_CHARS,
    staleTime: 60_000,
    retry: false,
  });

  const suggestions = typed.length >= SUGGEST_MIN_CHARS && term === typed ? suggestionList(suggest.data) : [];
  const options: Option[] = !typed
    ? recent.length
      ? recent.map((entry, index) => ({ id: `${idPrefix}-recent-${index}`, term: entry, group: "recent" }))
      : (extras?.popular || []).map((entry, index) => ({ id: `${idPrefix}-popular-${index}`, term: entry, group: "popular" }))
    : typed.length >= SUGGEST_MIN_CHARS
      ? [
          ...suggestions.map((entry, index) => ({ id: `${idPrefix}-suggestion-${index}`, term: entry, group: "suggestions" as const })),
          ...nameMatches(extras?.categories || [], typed).map((entry, index) => ({
            id: `${idPrefix}-category-${index}`,
            term: entry.name,
            href: entry.href,
            group: "categories" as const,
          })),
          ...nameMatches(extras?.brands || [], typed).map((entry, index) => ({
            id: `${idPrefix}-brand-${index}`,
            term: entry.name,
            href: entry.href,
            group: "brands" as const,
          })),
          { id: `${idPrefix}-all`, term: typed, group: "all" },
        ]
      : [];
  const loading = typed.length >= SUGGEST_MIN_CHARS && (term !== typed || suggest.isFetching) && suggestions.length === 0;
  const failed = typed.length >= SUGGEST_MIN_CHARS && term === typed && suggest.isError;
  const expanded = open && (options.length > 0 || loading || failed);
  const activeOption = active >= 0 && active < options.length ? options[active] : null;
  const listId = `${idPrefix}-list`;

  const choose = (option: Option | null) => {
    if (option?.href && extras) {
      setOpen(false);
      setActive(-1);
      extras.onOpen(option.href);
      return;
    }
    const value = option ? option.term : typed;
    if (!value) return;
    setOpen(false);
    setActive(-1);
    onSearch(value);
  };

  const onKeyDown = (event: React.KeyboardEvent<HTMLInputElement>) => {
    if (event.key === "ArrowDown" || event.key === "ArrowUp") {
      event.preventDefault();
      setOpen(true);
      setActive(moveActive(active, options.length, event.key));
    } else if (event.key === "Enter") {
      event.preventDefault();
      choose(expanded ? activeOption : null);
    } else if (event.key === "Escape") {
      if (expanded) {
        event.preventDefault();
        setOpen(false);
        setActive(-1);
      }
    }
  };

  const group = (name: Option["group"], heading: string) => {
    const items = options.map((option, index) => ({ option, index })).filter(({ option }) => option.group === name);
    if (!items.length) return null;
    return (
      <div role="group" aria-label={heading}>
        {name !== "all" && (
          <div aria-hidden className="px-3 pt-2 pb-1 text-xs font-semibold uppercase tracking-wide text-muted-foreground">
            {heading}
          </div>
        )}
        {items.map(({ option, index }) => (
          <div
            key={option.id}
            id={option.id}
            role="option"
            aria-selected={index === active}
            // Keep the focus in the text box, so the list stays open until the choice is made.
            onMouseDown={(event) => event.preventDefault()}
            onClick={() => choose(option)}
            onMouseEnter={() => setActive(index)}
            className={`px-3 py-2 text-sm cursor-pointer ${index === active ? "bg-muted" : ""} ${name === "all" ? "font-semibold border-t border-border" : ""}`}
            style={name === "all" ? { color: primary } : undefined}
          >
            {name === "all" ? (
              <>{t("See all results for \"{term}\"", { term: option.term })}</>
            ) : (
              highlightParts(option.term, ["suggestions", "categories", "brands"].includes(name) ? typed : "").map((part, partIndex) =>
                part.match ? (
                  <mark key={partIndex} className="bg-transparent font-bold text-inherit">
                    {part.text}
                  </mark>
                ) : (
                  <span key={partIndex}>{part.text}</span>
                ),
              )
            )}
          </div>
        ))}
      </div>
    );
  };

  return (
    <div className={`relative ${className ?? ""}`}>
      <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" aria-hidden />
      <Input
        role="combobox"
        aria-label={label}
        aria-expanded={expanded}
        aria-controls={listId}
        aria-autocomplete="list"
        aria-activedescendant={expanded && activeOption ? activeOption.id : undefined}
        autoComplete="off"
        value={query}
        placeholder={placeholder}
        onChange={(event) => {
          onQueryChange(event.target.value);
          setOpen(true);
          setActive(-1);
        }}
        onFocus={() => setOpen(true)}
        onBlur={() => {
          setOpen(false);
          setActive(-1);
        }}
        onKeyDown={onKeyDown}
        className="pl-10 h-10 rounded-full bg-muted/60 border-none focus-visible:ring-2"
        style={{ "--tw-ring-color": primary } as React.CSSProperties}
      />
      <div
        id={listId}
        role="listbox"
        aria-label={t("Search suggestions for {value}", { value: label.replace(/^Search medicines at /, "") })}
        hidden={!expanded}
        className="absolute left-0 right-0 top-full mt-1 z-50 rounded-xl border border-border bg-background shadow-lg overflow-hidden py-1"
      >
        {group("recent", t("Recent searches"))}
        {group("popular", t("Popular searches"))}
        {group("suggestions", t("Suggestions"))}
        {group("categories", t("Categories"))}
        {group("brands", t("Brands"))}
        {loading && <div className="px-3 py-2 text-sm text-muted-foreground">{t("Looking for suggestions...")}</div>}
        {failed && <div className="px-3 py-2 text-sm text-muted-foreground">{t("Suggestions are unavailable right now.")}</div>}
        {group("all", t("All results"))}
      </div>
    </div>
  );
}
