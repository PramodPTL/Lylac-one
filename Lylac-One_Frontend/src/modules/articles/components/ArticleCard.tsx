import Link from "next/link";
import type { ReadableArticleCard } from "@/types/api";
import { readingTime } from "../lib/articleText";
import { type Translate } from "@/i18n/translate";

/** One published article in a list, with who reviewed it. */
export function ArticleCard({ article, headingLevel = 3, href, t }: { article: ReadableArticleCard; headingLevel?: 2 | 3; href?: string; t: Translate }) {
  const Heading = headingLevel === 2 ? "h2" : "h3";
  return (
    <li className="rounded-xl border bg-card p-4 flex flex-col gap-2">
      <span className="text-xs font-semibold uppercase tracking-wide text-muted-foreground">{article.category}</span>
      <Heading className="text-base font-bold leading-snug">
        <Link href={href ?? article.canonicalPath} className="hover:underline">{article.title}</Link>
      </Heading>
      <p className="text-sm text-muted-foreground">{article.summary}</p>
      <p className="mt-auto text-xs text-muted-foreground">
        {readingTime(article.readingMinutes, t)}
        {article.reviewer ? ` · ${t("Reviewed by {name}, {qualification}", { name: article.reviewer.name, qualification: article.reviewer.qualification })}` : ""}
      </p>
    </li>
  );
}
