import Link from "next/link";
import type { Metadata } from "next";
import { notFound, redirect } from "next/navigation";
import { getStorefrontFeatures } from "@/modules/offers/services/offers.service";
import { listArticles } from "@/modules/articles/services/articles.service";
import { ArticleCard } from "@/modules/articles/components/ArticleCard";
import { ArticlePager, articlePage } from "@/modules/articles/components/ArticlePager";
import { HealthChrome } from "@/modules/articles/components/HealthChrome";
import { requestOrigin } from "@/app/[storeSlug]/storeLoader";
import { getT } from "@/i18n/server";

// Lylac-One's health library (storefront plan R5, §9.4): published, reviewed articles only.
// Not found while articles are switched off (ADR 0044).
type Props = { searchParams: Promise<{ article?: string; page?: string }> };

// Each page of the list after the first is its own address (ADR 0050).
export async function generateMetadata({ searchParams }: Props): Promise<Metadata> {
  const t = await getT();
  const page = articlePage((await searchParams).page);
  return {
    title: page > 1 ? `${t("Health articles")} (${t("Page {page}", { page })}) | Lylac-One` : `${t("Health articles")} | Lylac-One`,
    description: t("Plain-language articles on using medicines safely, each checked by a medical reviewer."),
    alternates: { canonical: `${await requestOrigin()}/health${page > 1 ? `?page=${page}` : ""}` },
  };
}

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
  // pages count from 1 in the address, as on every other list (ADR 0050); the API counts from 0
  const current = articlePage(page);
  const list = await listArticles({ page: current - 1, count: 12 }).catch(() => null);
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
      ) : list.totalPages > 0 ? (
        <p className="mt-6">
          {t("There is no page {page}.", { page: current })}{" "}
          <Link href="/health" className="font-semibold hover:underline">{t("First page")}</Link>
        </p>
      ) : (
        <p className="mt-6">{t("No articles are published yet.")}</p>
      )}
      <ArticlePager t={t} page={current} totalPages={list.totalPages} hrefFor={(n) => (n > 1 ? `/health?page=${n}` : "/health")} />
    </HealthChrome>
  );
}
