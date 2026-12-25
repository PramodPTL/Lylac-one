import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { ArticleView } from "@/modules/articles/components/ArticleView";
import { HealthChrome } from "@/modules/articles/components/HealthChrome";
import { articleMetadata } from "@/modules/articles/lib/articleMetadata";
import { loadPublishedArticle } from "@/modules/articles/lib/loadArticle";
import { requestOrigin } from "@/app/[storeSlug]/storeLoader";

// One published health article (storefront plan R5, §9.4). A draft, an article in review, an
// archived one or one overdue for review is not found, and so is every article while the switch is off.
type Props = { params: Promise<{ slug: string }> };

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const { slug } = await params;
  const article = await loadPublishedArticle(slug).catch(() => null);
  return article ? articleMetadata(article, await requestOrigin()) : {};
}

export default async function HealthArticlePage({ params }: Props) {
  const { slug } = await params;
  const article = await loadPublishedArticle(slug);
  if (!article) notFound();
  return (
    <HealthChrome>
      <ArticleView article={article} listHref="/health" articleHref={(s) => `/health/${s}`}
        askHref="/" askLabel="ask the pharmacist at your local store" />
    </HealthChrome>
  );
}
