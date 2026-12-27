import Link from "next/link";
import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { storePaths } from "@/lib/storeSlug";
import { getStorefrontFeatures } from "@/modules/offers/services/offers.service";
import { listArticles } from "@/modules/articles/services/articles.service";
import { ArticleCard } from "@/modules/articles/components/ArticleCard";
import { ArticlePager, articlePage } from "@/modules/articles/components/ArticlePager";
import { loadStoreBySlug, requestOrigin, type StoreRouteParams } from "../storeLoader";
import { getT } from "@/i18n/server";

// Lylac-One's health articles inside a pharmacy's pages (storefront plan R5, §12): the same
// published articles as /health, which stays their one canonical address. Pharmacies do not write
// their own yet (decision S7 (c)). Not found while articles are switched off.
export async function generateMetadata({ params }: StoreRouteParams): Promise<Metadata> {
  const { storeSlug } = await params;
  // decided here as well as in the page, so a switched-off list answers 404 and not a not-found
  // page with 200 (the store's loading state starts the page before the page itself runs)
  if (!(await getStorefrontFeatures()).articles) notFound();
  try {
    const store = await loadStoreBySlug(storeSlug);
    if (!store) return {};
    const t = await getT();
    return { title: t("Health articles at {name}", { name: store.name }), alternates: { canonical: `${await requestOrigin()}/health` } };
  } catch {
    return {};
  }
}

type StoreArticlesProps = StoreRouteParams & { searchParams?: Promise<{ page?: string }> };

export default async function StoreArticlesPage({ params, searchParams }: StoreArticlesProps) {
  const { storeSlug } = await params;
  // pages count from 1 in the address (ADR 0050); the API counts from 0
  const current = articlePage((await searchParams)?.page);
  if (!(await getStorefrontFeatures()).articles) notFound();
  const store = await loadStoreBySlug(storeSlug);
  if (!store) notFound();
  const list = await listArticles({ page: current - 1, count: 24 }).catch(() => null);
  if (!list) notFound();
  const t = await getT();
  return (
    <main id="main" className="container max-w-4xl py-8">
      <h1 className="text-2xl md:text-3xl font-extrabold tracking-tight">{t("Health articles")}</h1>
      <p className="mt-2 text-muted-foreground">{t("Plain-language guides from Lylac-One, each checked by a medical reviewer.")}</p>
      {list.articles.length ? (
        <ul className="mt-6 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {list.articles.map((card) => (
            <ArticleCard key={card.id} t={t} article={card} headingLevel={2} href={storePaths.article(store.slug, card.slug)} />
          ))}
        </ul>
      ) : list.totalPages > 0 ? (
        <p className="mt-6">
          {t("There is no page {page}.", { page: current })}{" "}
          <Link href={storePaths.articles(store.slug)} className="font-semibold hover:underline">{t("First page")}</Link>
        </p>
      ) : (
        <p className="mt-6">{t("No articles are published yet.")}</p>
      )}
      <ArticlePager
        t={t}
        page={current}
        totalPages={list.totalPages}
        hrefFor={(n) => (n > 1 ? `${storePaths.articles(store.slug)}?page=${n}` : storePaths.articles(store.slug))}
      />
    </main>
  );
}
