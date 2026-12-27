import Link from "next/link";
import type { ReadableArticle } from "@/types/api";
import { articleDate, readingTime } from "../lib/articleText";
import { ArticleBody } from "./ArticleBody";
import { ArticleCard } from "./ArticleCard";
import { type Translate } from "@/i18n/translate";

/** A published article with its author, reviewer, dates and the advice note (storefront plan §9.4). */
export function ArticleView({ article, listHref, articleHref, askHref, askLabel, t }: {
  article: ReadableArticle;
  /** Where "Health articles" in the breadcrumb leads. */
  listHref: string;
  /** Where a related article leads. */
  articleHref: (slug: string) => string;
  askHref: string;
  askLabel: string;
  t: Translate;
}) {
  const reviewed = articleDate(article.reviewedAt, t);
  const published = articleDate(article.publishedAt, t);
  return (
    <>
      <nav aria-label={t("Breadcrumb")} className="text-sm text-muted-foreground">
        <Link href={listHref} className="hover:underline">{t("Health articles")}</Link> <span aria-hidden="true">/</span> {article.category}
      </nav>
      <article className="mt-4">
        <h1 className="text-2xl md:text-3xl font-extrabold tracking-tight">{article.title}</h1>
        <p className="mt-2 text-muted-foreground">{article.summary}</p>
        <dl className="mt-4 grid gap-1 text-sm text-muted-foreground">
          <div><dt className="inline font-semibold">{t("Written by")} </dt><dd className="inline">{article.author}</dd></div>
          {article.reviewer && (
            <div>
              <dt className="inline font-semibold">{t("Medically reviewed by")} </dt>
              <dd className="inline">{article.reviewer.name}, {article.reviewer.qualification}{reviewed ? t(" on {date}", { date: reviewed }) : ""}</dd>
            </div>
          )}
          {published && <div><dt className="inline font-semibold">{t("Published")} </dt><dd className="inline">{published}</dd></div>}
          <div><dt className="sr-only">{t("Reading time")}</dt><dd>{readingTime(article.readingMinutes, t)}</dd></div>
        </dl>
        <div className="mt-6">
          <ArticleBody blocks={article.blocks} />
        </div>
        <p className="mt-8 rounded-lg border p-4 text-sm">
          {t.rich("This article does not replace medical advice. For questions about your own medicines, {ask}.", {
            ask: <Link href={askHref} className="font-semibold underline">{askLabel}</Link>,
          })}
        </p>
      </article>
      {article.related.length > 0 && (
        <section className="mt-10" aria-labelledby="related-articles">
          <h2 id="related-articles" className="text-xl font-extrabold">{t("More in {category}", { category: article.category })}</h2>
          <ul className="mt-4 grid gap-3 sm:grid-cols-2">
            {article.related.map((card) => <ArticleCard key={card.id} t={t} article={card} href={articleHref(card.slug)} />)}
          </ul>
        </section>
      )}
    </>
  );
}
