import type { Metadata } from "next";
import { headers } from "next/headers";
import { notFound } from "next/navigation";
import { jsonLdText, nonceFromPolicy } from "@/modules/product/lib/productInfo";
import { articleData } from "@/modules/seo/structuredData";
import { assetUrl } from "@/modules/store/lib/typedLink";
import { ArticleView } from "@/modules/articles/components/ArticleView";
import { HealthChrome } from "@/modules/articles/components/HealthChrome";
import { articleMetadata } from "@/modules/articles/lib/articleMetadata";
import { loadPublishedArticle } from "@/modules/articles/lib/loadArticle";
import { requestOrigin } from "@/app/[storeSlug]/storeLoader";
import { getT } from "@/i18n/server";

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
  // the article, its author and its reviewer for search engines (storefront plan §16.2, R6)
  const origin = await requestOrigin();
  const data = articleData({
    title: article.title, summary: article.summary, url: origin + article.canonicalPath, author: article.author,
    reviewer: article.reviewer, publishedAt: article.publishedAt, reviewedAt: article.reviewedAt, image: assetUrl(article.cover),
  });
  const t = await getT();
  const nonce = nonceFromPolicy((await headers()).get("content-security-policy"));
  return (
    <HealthChrome t={t}>
      <script type="application/ld+json" nonce={nonce} dangerouslySetInnerHTML={{ __html: jsonLdText(data) }} />
      <ArticleView article={article} listHref="/health" articleHref={(s) => `/health/${s}`}
        askHref="/" askLabel={t("ask the pharmacist at your local store")} t={t} />
    </HealthChrome>
  );
}
