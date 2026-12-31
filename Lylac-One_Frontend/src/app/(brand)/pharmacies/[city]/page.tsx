import type { Metadata } from "next";
import { cache } from "react";
import { notFound } from "next/navigation";
import { getBrandT } from "@/modules/brand/i18n/server";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { PharmacyDirectory } from "@/modules/directory/components/PharmacyDirectory";
import type { AddressParams } from "@/modules/directory/lib/medicinesQuery";
import { cityFromSlug, parsePharmaciesQuery, pharmaciesHref } from "@/modules/directory/lib/pharmaciesQuery";
import { listCities } from "@/modules/directory/services/directory.service";

type Props = { params: Promise<{ city: string }>; searchParams: Promise<AddressParams> };

const loadCities = cache(() => listCities().catch(() => null));

/** The city of the address; 404 when no listed pharmacy is there. Null cities: the list could not be loaded. */
async function load(params: Props["params"]) {
  const cities = await loadCities();
  const city = cities && cityFromSlug(cities, (await params).city);
  if (cities && !city) notFound();
  return { cities, city };
}

export async function generateMetadata({ params, searchParams }: Props): Promise<Metadata> {
  const { city } = await load(params);
  const b = await getBrandT();
  if (!city) return { title: `${b("Pharmacies on Lylac-One")} | Lylac-One`, robots: { index: false } };
  const { q, page } = parsePharmaciesQuery(await searchParams);
  const metadata = await brandMetadata({
    title: b("Pharmacies in {city}", { city: city.name }),
    description: b("Local pharmacies in {city} with an online store on Lylac-One, each with its address and store page.", { city: city.name }),
    path: pharmaciesHref(city.name, { page }),
  });
  return q ? { ...metadata, robots: { index: false, follow: true } } : metadata;
}

export default async function CityPage({ params, searchParams }: Props) {
  const { cities, city } = await load(params);
  return <PharmacyDirectory city={city} cities={cities} query={parsePharmaciesQuery(await searchParams)} />;
}
