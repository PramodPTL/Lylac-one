"use client";

import Link from "next/link";
import { storePaths } from "@/lib/storeSlug";
import type { HomeContext } from "@/modules/store/sections/context";
import type { PlacedSection } from "@/modules/store/sections/layout";
import { useStoreOffers } from "../hooks/useOffers";
import { OffersList } from "./OffersList";
import { useT } from "@/i18n/LanguageProvider";

/** The OFFERS home section (storefront plan §7, R3): live codes, hidden when none or switched off. */
export function OffersSection({ ctx, section }: { ctx: HomeContext; section: PlacedSection }) {
  const t = useT();
  const { offers } = useStoreOffers(ctx.store.code);
  const limit = Math.min(12, Math.max(1, Number(section.settings.limit) || 6));
  if (offers.length === 0) return null;
  const title = section.record?.title || t("Offers at {name}", { name: ctx.store.name });
  const id = `offers-${section.key}`;
  return (
    <section id="offers" className="container mt-10" aria-labelledby={id}>
      <div className="flex items-end justify-between gap-4 mb-4">
        <h2 id={id} className="text-xl md:text-2xl font-extrabold tracking-tight">{title}</h2>
        {offers.length > limit && (
          <Link href={storePaths.offers(ctx.store.slug)} className="text-sm font-semibold hover:underline" style={{ color: ctx.theme.primary }}>
            {t("All offers")}
          </Link>
        )}
      </div>
      <OffersList offers={offers.slice(0, limit)} currency={ctx.store.currency} accent={ctx.theme.primary} storeCode={ctx.store.code} />
    </section>
  );
}
