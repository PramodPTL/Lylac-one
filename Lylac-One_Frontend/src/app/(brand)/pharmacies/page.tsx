import type { Metadata } from "next";
import { getBrandT } from "@/modules/brand/i18n/server";
import { brandMetadata } from "@/modules/brand/lib/brandMetadata";
import { PharmacyDirectory } from "@/modules/directory/components/PharmacyDirectory";
import type { AddressParams } from "@/modules/directory/lib/medicinesQuery";
import { parsePharmaciesQuery, pharmaciesHref } from "@/modules/directory/lib/pharmaciesQuery";
import { listCities } from "@/modules/directory/services/directory.service";

type Props = { searchParams: Promise<AddressParams> };

export async function generateMetadata({ searchParams }: Props): Promise<Metadata> {
  const b = await getBrandT();
  const { q, page } = parsePharmaciesQuery(await searchParams);
  const metadata = await brandMetadata({
    title: b("Pharmacies on Lylac-One"),
    description: b("Local pharmacies with an online store on Lylac-One, by city, each with its address and store page."),
    path: pharmaciesHref(null, { page }),
  });
  return q ? { ...metadata, robots: { index: false, follow: true } } : metadata;
}

export default async function PharmaciesPage({ searchParams }: Props) {
  const cities = await listCities().catch(() => null);
  return <PharmacyDirectory city={null} cities={cities} query={parsePharmaciesQuery(await searchParams)} />;
}
