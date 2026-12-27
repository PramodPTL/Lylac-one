import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { storePaths } from "@/lib/storeSlug";
import { ArticleView } from "@/modules/articles/components/ArticleView";
import { articleMetadata } from "@/modules/articles/lib/articleMetadata";
import { loadPublishedArticle } from "@/modules/articles/lib/loadArticle";
import { loadStoreBySlug, requestOrigin } from "../../storeLoader";
import { getT } from "@/i18n/server";

// A library article inside a pharmacy's pages (storefront plan R5, §12). Its canonical address is
// /health/<slug>, so search engines count it once; it is not in the store's sitemap.
type Props = { params: Promise<{ storeSlug: string; articleSlug: string }> };

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const { articleSlug } = await params;
  const article = await loadPublishedArticle(articleSlug).catch(() => null);
  // a draft or a switched-off article answers 404 here, before the store's loading state starts the page
  if (!article) notFound();
  return articleMetadata(article, await requestOrigin());
}

export default async function StoreArticlePage({ params }: Props) {
  const { storeSlug, articleSlug } = await params;
  const [store, article] = await Promise.all([loadStoreBySlug(storeSlug), loadPublishedArticle(articleSlug)]);
  if (!store || !article) notFound();
  const t = await getT();
  return (
    <main id="main" className="container max-w-3xl py-8">
      <ArticleView article={article} listHref={storePaths.articles(store.slug)}
        articleHref={(s) => storePaths.article(store.slug, s)}
        askHref={storePaths.about(store.slug)} askLabel={t("ask the pharmacist at {name}", { name: store.name })} t={t} />
    </main>
  );
}
