import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import { helpTopic } from "@/modules/brand/content/help/articles";
import { getBrandT } from "@/modules/brand/i18n/server";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";
import { helpHref } from "@/modules/brand/lib/helpPaths";

type Props = { params: Promise<{ category: string }> };

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const topic = helpTopic((await params).category);
  if (!topic) return {};
  const b = await getBrandT();
  return brandMetadata({ title: `${b(topic.name)}: ${b("help")}`, description: `${b("Help from Lylac-One.")} ${b(topic.summary)}`, path: helpHref(topic.slug) });
}

export default async function HelpTopicPage({ params }: Props) {
  const topic = helpTopic((await params).category);
  if (!topic) notFound();
  const b = await getBrandT();
  return (
    <div className="container max-w-3xl py-10 md:py-16">
      <Link href={BRAND_PAGES.help.path} className="font-semibold underline underline-offset-4">{b("Help centre")}</Link>
      <h1 className="mt-4 text-3xl font-extrabold tracking-tight md:text-4xl">{b(topic.name)}</h1>
      <p className="mt-3 text-lg text-muted-foreground">{b(topic.summary)}</p>
      <ul className="mt-8 divide-y rounded-2xl border bg-card">
        {topic.articles.map((article) => (
          <li key={article.slug}>
            <Link href={helpHref(topic.slug, article.slug)} className="block px-5 py-4 font-semibold hover:bg-accent">{b(article.title)}</Link>
          </li>
        ))}
      </ul>
    </div>
  );
}
