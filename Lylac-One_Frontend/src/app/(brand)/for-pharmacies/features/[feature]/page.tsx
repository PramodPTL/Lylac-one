import type { Metadata } from "next";
import Image from "next/image";
import Link from "next/link";
import { notFound } from "next/navigation";
import { CtaBand } from "@/modules/brand/components/CtaBand";
import { FeatureCards } from "@/modules/brand/components/FeatureCards";
import { TOUR_STOPS } from "@/modules/brand/components/ProductTour";
import { featureGroup, featureHref } from "@/modules/brand/content/features";
import { getBrandT } from "@/modules/brand/i18n/server";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";

type Props = { params: Promise<{ feature: string }> };

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const group = featureGroup((await params).feature);
  if (!group) return {};
  const b = await getBrandT();
  return brandMetadata({
    title: `${b(group.name)}: ${b("for pharmacies")}`,
    description: `${b(group.summary)} ${group.features.map((feature) => b(feature.name)).join(", ")}.`,
    path: featureHref(group.id),
  });
}

export default async function FeaturePage({ params }: Props) {
  const group = featureGroup((await params).feature);
  if (!group) notFound();
  const b = await getBrandT();
  const pictures = TOUR_STOPS.filter((stop) => stop.group === group.id);
  return (
    <>
      <div className="container py-10 md:py-16">
        <nav aria-label={b("Where you are")} className="text-sm">
          <Link href={BRAND_PAGES.features.path} className="inline-block py-1 underline underline-offset-4">{b("All features")}</Link>
        </nav>
        <h1 className="mt-3 text-3xl font-extrabold tracking-tight text-balance md:text-4xl">{b(group.name)}</h1>
        <p className="mt-3 max-w-2xl text-lg text-muted-foreground">{b(group.summary)}</p>

        {pictures.length > 0 && (
          <div className="mt-8 space-y-6">
            {pictures.map((stop) => (
              <Image key={stop.title} src={stop.picture} alt={b(stop.alt)} sizes="(min-width: 1024px) 960px, 100vw" className="h-auto w-full max-w-4xl rounded-xl border shadow-md" />
            ))}
            <p className="text-sm">{b("The pictures show Lylac-One with made-up demo data.")}</p>
          </div>
        )}

        <dl className="mt-10 grid gap-x-10 gap-y-8 md:grid-cols-2">
          {group.features.map((feature) => (
            <div key={feature.name}>
              <dt className="text-lg font-semibold">{b(feature.name)}</dt>
              <dd className="mt-1 leading-relaxed text-muted-foreground">{b(feature.text ?? "")}</dd>
            </div>
          ))}
        </dl>
      </div>

      <CtaBand title={b("See it with your own questions")} text={b("We show you the store, the order screen and the billing counter.")} />

      <section className="container py-14">
        <h2 className="mb-6 text-2xl font-bold">{b("More features")}</h2>
        <FeatureCards except={group.id} />
      </section>
    </>
  );
}
