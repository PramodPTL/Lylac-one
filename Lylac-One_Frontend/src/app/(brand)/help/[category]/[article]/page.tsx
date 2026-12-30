import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import { ArticleFeedback } from "@/modules/brand/components/ArticleFeedback";
import { helpArticle, type HelpArticle } from "@/modules/brand/content/help/articles";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";
import { helpHref } from "@/modules/brand/lib/helpPaths";

type Props = { params: Promise<{ category: string; article: string }> };

const firstText = (article: HelpArticle) => {
  const part = article.body[0];
  return typeof part === "string" ? part : part.steps.join(" ");
};

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const { category, article } = await params;
  const found = helpArticle(category, article);
  if (!found) return {};
  return brandMetadata({ title: found.article.title, description: firstText(found.article), path: helpHref(category, article) });
}

export default async function HelpArticlePage({ params }: Props) {
  const { category, article: slug } = await params;
  const found = helpArticle(category, slug);
  if (!found) notFound();
  const { topic, article } = found;
  const others = topic.articles.filter((other) => other.slug !== slug);
  return (
    <div className="container max-w-3xl py-10 md:py-16">
      <nav aria-label="Where you are" className="flex flex-wrap gap-2 font-semibold">
        <Link href={BRAND_PAGES.help.path} className="underline underline-offset-4">Help centre</Link>
        <span aria-hidden>/</span>
        <Link href={helpHref(topic.slug)} className="underline underline-offset-4">{topic.name}</Link>
      </nav>
      <article>
        <h1 className="mt-4 text-3xl font-extrabold tracking-tight text-balance md:text-4xl">{article.title}</h1>
        <div className="mt-6 space-y-4 text-lg leading-relaxed">
          {article.body.map((part, index) =>
            typeof part === "string" ? (
              <p key={index}>{part}</p>
            ) : (
              <ol key={index} className="list-decimal space-y-2 pl-6">
                {part.steps.map((step) => <li key={step}>{step}</li>)}
              </ol>
            ),
          )}
        </div>
      </article>
      <ArticleFeedback />
      {others.length > 0 && (
        <section className="mt-10">
          <h2 className="text-xl font-bold">More about {topic.name.toLowerCase()}</h2>
          <ul className="mt-3">
            {others.map((other) => (
              <li key={other.slug}>
                <Link href={helpHref(topic.slug, other.slug)} className="block py-1.5 underline underline-offset-4">{other.title}</Link>
              </li>
            ))}
          </ul>
        </section>
      )}
    </div>
  );
}
