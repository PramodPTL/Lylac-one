"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { getManufacturer } from "@/modules/medicine/services/medicine.service";
import { plainText } from "../lib/productInfo";
import { useT } from "@/i18n/LanguageProvider";

/**
 * The product's brand at this store (customer frontend 5.7): its name and description, and a link
 * to the store's other products of that brand. Hidden when the call fails, when the brand is the
 * placeholder made at store sign-up (DEFAULT) or when there is nothing beyond the name to say.
 */
export function ManufacturerCard({
  id,
  code,
  storeCode,
  moreHref,
}: {
  id: number | null | undefined;
  code?: string | null;
  storeCode: string;
  moreHref: string;
}) {
  const t = useT();
  const usable = id != null && code?.toUpperCase() !== "DEFAULT";
  const manufacturer = useQuery({
    queryKey: ["store-manufacturer", storeCode, id],
    queryFn: () => getManufacturer(id as number, storeCode),
    enabled: usable,
    staleTime: 5 * 60_000,
  });
  const name = manufacturer.data?.description?.name?.trim() || "";
  const about = plainText(manufacturer.data?.description?.description);
  if (!usable || !manufacturer.data || !name || manufacturer.data.code?.toUpperCase() === "DEFAULT") return null;
  return (
    <section className="rounded-2xl border p-4" aria-labelledby="product-brand">
      <h2 id="product-brand" className="text-lg font-bold">
        {t("About {name}", { name })}
      </h2>
      {about && <p className="mt-2 text-sm text-muted-foreground whitespace-pre-line">{about}</p>}
      <Link href={moreHref} className="mt-3 inline-block text-sm font-semibold underline">
        {t("More from {name}", { name })}
      </Link>
    </section>
  );
}
