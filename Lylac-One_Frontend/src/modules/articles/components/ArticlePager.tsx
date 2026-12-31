import Link from "next/link";
import { type Translate } from "@/i18n/translate";
import { pagerItems } from "@/lib/pager";

/**
 * Numbered pages of an article list, drawn on the server so every page has its own address and
 * links that search engines follow (ADR 0050). Pages count from 1 in the address.
 */
export function ArticlePager({
  page,
  totalPages,
  hrefFor,
  t,
  labels = { pages: t("Article pages"), previous: t("Newer articles"), next: t("Older articles") },
}: {
  page: number;
  totalPages: number;
  hrefFor: (page: number) => string;
  t: Translate;
  /** For another list than articles. */
  labels?: { pages: string; previous: string; next: string };
}) {
  if (totalPages <= 1) return null;
  const link = "min-w-10 px-3 h-10 inline-flex items-center justify-center rounded-full border border-border text-sm font-semibold hover:underline";
  return (
    <nav className="mt-6 flex flex-wrap items-center gap-2" aria-label={labels.pages}>
      {page > 1 && (
        <Link href={hrefFor(page - 1)} rel="prev" className={link}>
          {labels.previous}
        </Link>
      )}
      {pagerItems(page, totalPages).map((item, i) =>
        item === "gap" ? (
          <span key={`gap-${i}`} aria-hidden="true" className="px-1 text-muted-foreground">
            …
          </span>
        ) : item === page ? (
          <span key={item} aria-current="page" className={`${link} bg-foreground text-background`}>
            <span className="sr-only">{t("Page {page} of {totalPages}", { page, totalPages })}</span>
            <span aria-hidden="true">{item}</span>
          </span>
        ) : (
          <Link key={item} href={hrefFor(item)} className={link} aria-label={t("Page {page}", { page: item })}>
            {item}
          </Link>
        ),
      )}
      {page < totalPages && (
        <Link href={hrefFor(page + 1)} rel="next" className={link}>
          {labels.next}
        </Link>
      )}
    </nav>
  );
}

/** The page asked for in the address, counted from 1; anything else is page 1. */
export function articlePage(raw: string | string[] | undefined): number {
  const value = Number.parseInt(Array.isArray(raw) ? raw[0] ?? "" : raw ?? "", 10);
  return Number.isFinite(value) && value > 0 ? value : 1;
}
