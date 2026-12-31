"use client";

import { useMemo, useState } from "react";
import Link from "next/link";
import { Search } from "lucide-react";
import { useBrandT } from "../i18n/BrandTextsProvider";
import { BRAND_PAGES } from "../lib/brandPaths";
import { searchHelp, translatedTopics } from "../lib/helpSearch";
import { helpHref } from "../lib/helpPaths";

const MOST = 8;

/** Searches the help articles while the visitor types. */
export function HelpSearch() {
  const [query, setQuery] = useState("");
  const b = useBrandT();
  const topics = useMemo(() => translatedTopics(b), [b]);
  const hits = searchHelp(query, topics).slice(0, MOST);
  const searched = query.trim().length > 1;
  return (
    <div role="search">
      <label htmlFor="help-search" className="sr-only">{b("Search the help centre")}</label>
      <div className="relative max-w-2xl">
        <Search aria-hidden className="pointer-events-none absolute left-4 top-1/2 h-5 w-5 -translate-y-1/2 text-muted-foreground" />
        <input
          id="help-search"
          type="search"
          autoComplete="off"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          placeholder={b("Search, for example: cancel order")}
          className="h-14 w-full rounded-full border border-input bg-background pl-12 pr-5 text-base shadow-xs focus-visible:outline-hidden focus-visible:ring-2 focus-visible:ring-ring"
        />
      </div>
      <p role="status" className="sr-only">{searched ? b("{count} answers", { count: hits.length }) : ""}</p>
      {searched && hits.length > 0 && (
        <ul className="mt-4 max-w-2xl divide-y rounded-2xl border bg-card">
          {hits.map(({ topic, article }) => (
            <li key={article.slug}>
              <Link href={helpHref(topic.slug, article.slug)} className="block px-5 py-3.5 hover:bg-accent">
                <span className="font-semibold">{article.title}</span>
                <span className="block text-sm text-muted-foreground">{topic.name}</span>
              </Link>
            </li>
          ))}
        </ul>
      )}
      {searched && hits.length === 0 && (
        <p className="mt-4">
          {b.rich("No answer found. Try another word, or {contact}.", {
            contact: <Link href={BRAND_PAGES.contact.path} className="font-semibold underline">{b("contact us")}</Link>,
          })}
        </p>
      )}
    </div>
  );
}
