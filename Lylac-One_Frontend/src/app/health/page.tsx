import type { Metadata } from "next";
import { notFound, redirect } from "next/navigation";
import { getStorefrontFeatures } from "@/modules/offers/services/offers.service";
import { listArticles } from "@/modules/articles/services/articles.service";
import { ArticleCard } from "@/modules/articles/components/ArticleCard";
import { HealthChrome } from "@/modules/articles/components/HealthChrome";
import { requestOrigin } from "@/app/[storeSlug]/storeLoader";
import { getT } from "@/i18n/server";

// Lylac-One's health library (storefront plan R5, §9.4): published, reviewed articles only.
// Not found while articles are switched off (ADR 0044).
export async function generateMetadata(): Promise<Metadata> {
  const t = await getT();
  return {
    title: `${t("Health articles")} | Lylac-One`,
    description: t("Plain-language articles on using medicines safely, each checked by a medical reviewer."),
    alternates: { canonical: `${await requestOrigin()}/health` },
  };
}

type Props = { searchParams: Promise<{ article?: string; page?: string }> };

export default async function HealthPage({ searchParams }: Props) {
  const features = await getStorefrontFeatures();
  if (!features.articles) notFound();
  const { article, page } = await searchParams;
  // a home-page link names an article by id; send the shopper to its address
  const linked = Number(article);
  if (Number.isInteger(linked) && linked > 0) {
    const found = await listArticles({ ids: [linked], count: 1 }).catch(() => null);
    const target = found?.articles[0]?.canonicalPath;
    if (target) redirect(target);
    notFound();
  }
  const current = Math.max(0, Number(page) || 0);
  const list = await listArticles({ page: current, count: 12 }).catch(() => null);
  if (!list) notFound();
  const t = await getT();
  return (
    <HealthChrome t={t}>
      <h1 className="text-2xl md:text-3xl font-extrabold tracking-tight">{t("Health articles")}</h1>
      <p className="mt-2 text-muted-foreground">
        {t("Plain-language guides on using medicines safely. A medical reviewer checks each article before it is published.")}
      </p>
      {list.articles.length ? (
        <ul className="mt-6 grid gap-3 sm:grid-cols-2">
          {list.articles.map((card) => <ArticleCard key={card.id} t={t} article={card} headingLevel={2} />)}
        </ul>
      ) : (
        <p className="mt-6">{t("No articles are published yet.")}</p>
      )}
      {list.totalPages > 1 && (
        <nav className="mt-6 flex gap-4 text-sm font-semibold" aria-label={t("Article pages")}>
          {current > 0 && <a href={`/health?page=${current - 1}`} className="hover:underline">{t("Newer articles")}</a>}
          {current + 1 < list.totalPages && <a href={`/health?page=${current + 1}`} className="hover:underline">{t("Older articles")}</a>}
        </nav>
      )}
    </HealthChrome>
  );
}
