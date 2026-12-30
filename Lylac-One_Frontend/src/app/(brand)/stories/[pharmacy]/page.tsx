import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import { storePaths } from "@/lib/storeSlug";
import { CtaBand } from "@/modules/brand/components/CtaBand";
import { story, storyHref } from "@/modules/brand/content/stories";
import { getBrandT } from "@/modules/brand/i18n/server";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";
import { requirePublished } from "@/modules/brand/lib/unpublished";

type Props = { params: Promise<{ pharmacy: string }> };

async function load(params: Props["params"]) {
  requirePublished("stories");
  return story((await params).pharmacy) ?? notFound();
}

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const entry = await load(params);
  return brandMetadata({ title: `${entry.pharmacy}, ${entry.city}`, description: entry.summary, path: storyHref(entry.slug) });
}

export default async function StoryPage({ params }: Props) {
  const entry = await load(params);
  const b = await getBrandT();
  return (
    <>
      <article className="container max-w-3xl py-10 md:py-16">
        <Link href={BRAND_PAGES.stories.path} className="inline-block py-1 text-sm underline underline-offset-4">{b("All stories")}</Link>
        <h1 className="mt-3 text-3xl font-extrabold tracking-tight text-balance md:text-4xl">{entry.pharmacy}</h1>
        <p className="mt-1 text-muted-foreground">{entry.city}</p>
        {entry.paragraphs.map((text) => <p key={text} className="mt-4 text-lg leading-relaxed">{text}</p>)}
        {entry.quote && (
          <figure className="mt-8 border-l-4 border-primary pl-5">
            <blockquote className="text-xl font-semibold">{entry.quote.text}</blockquote>
            <figcaption className="mt-2 text-muted-foreground">{entry.quote.person}</figcaption>
          </figure>
        )}
        {entry.storeSlug && (
          <Link href={storePaths.home(entry.storeSlug)} className="mt-8 inline-block font-semibold underline underline-offset-4">{b("Open store")}</Link>
        )}
      </article>
      <CtaBand title={b("See it with your own questions")} text={b("We show you the store, the order screen and the billing counter.")} />
    </>
  );
}
