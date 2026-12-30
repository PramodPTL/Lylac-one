import Link from "next/link";
import { CtaBand } from "@/modules/brand/components/CtaBand";
import { featureHref, liveFeatureGroups } from "@/modules/brand/content/features";
import { getBrandT } from "@/modules/brand/i18n/server";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";

export async function generateMetadata() {
  const b = await getBrandT();
  return brandMetadata({
    title: b("Features for pharmacies"),
    description: b("What a pharmacy can do with Lylac-One today: sell online, bill at the counter, and keep stock, money and GST figures in order."),
    path: BRAND_PAGES.features.path,
  });
}

export default async function FeaturesPage() {
  const b = await getBrandT();
  return (
    <>
      <div className="container py-10 md:py-16">
        <h1 className="max-w-3xl text-3xl font-extrabold tracking-tight text-balance md:text-4xl">{b("What your pharmacy can do with Lylac-One")}</h1>
        <p className="mt-3 max-w-2xl text-lg text-muted-foreground">{b("Everything here works today. Open a topic to read more.")}</p>
        <ul className="mt-10 divide-y border-y">
          {liveFeatureGroups().map((group) => (
            <li key={group.id} className="grid gap-4 py-8 md:grid-cols-3">
              <div>
                <h2 className="text-xl font-bold">{b(group.name)}</h2>
                <p className="mt-1 text-muted-foreground">{b(group.summary)}</p>
              </div>
              <div className="md:col-span-2">
                <ul className="grid gap-x-6 gap-y-2 sm:grid-cols-2">
                  {group.features.map((feature) => <li key={feature.name}>{b(feature.name)}</li>)}
                </ul>
                <Link href={featureHref(group.id)} className="mt-4 inline-block py-1 font-semibold text-primary underline underline-offset-4">
                  {b("More about: {topic}", { topic: b(group.name) })}
                </Link>
              </div>
            </li>
          ))}
        </ul>
      </div>
      <CtaBand title={b("See it with your own questions")} text={b("We show you the store, the order screen and the billing counter.")} />
    </>
  );
}
