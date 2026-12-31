import type { Metadata } from "next";
import Link from "next/link";
import { CtaBand } from "@/modules/brand/components/CtaBand";
import { STORIES, storyHref } from "@/modules/brand/content/stories";
import { getBrandT } from "@/modules/brand/i18n/server";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";
import { requirePublished } from "@/modules/brand/lib/unpublished";

export async function generateMetadata(): Promise<Metadata> {
  requirePublished("stories");
  const b = await getBrandT();
  const metadata = await brandMetadata({
    title: b("Stories from pharmacies"),
    description: b("Pharmacies tell how they work with Lylac-One."),
    path: BRAND_PAGES.stories.path,
  });
  return BRAND_PAGES.stories.ready ? metadata : { ...metadata, robots: { index: false } };
}

export default async function StoriesPage() {
  requirePublished("stories");
  const b = await getBrandT();
  return (
    <>
      <div className="container py-10 md:py-16">
        <h1 className="text-3xl font-extrabold tracking-tight text-balance md:text-4xl">{b("Stories from pharmacies")}</h1>
        <p className="mt-3 max-w-2xl text-lg text-muted-foreground">{b("Pharmacies tell how they work with Lylac-One.")}</p>
        {STORIES.length === 0 ? (
          <p className="mt-8 rounded-xl border p-6">{b("There are no stories yet.")}</p>
        ) : (
          <ul className="mt-8 grid gap-5 md:grid-cols-2">
            {STORIES.map((entry) => (
              <li key={entry.slug} className="rounded-2xl border bg-card p-6">
                <h2 className="text-xl font-bold">
                  <Link href={storyHref(entry.slug)} className="hover:underline">{entry.pharmacy}</Link>
                </h2>
                <p className="text-sm text-muted-foreground">{entry.city}</p>
                <p className="mt-3">{entry.summary}</p>
              </li>
            ))}
          </ul>
        )}
      </div>
      <CtaBand title={b("See it with your own questions")} text={b("We show you the store, the order screen and the billing counter.")} />
    </>
  );
}
