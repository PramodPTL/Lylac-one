"use client";

import Link from "next/link";
import { SmartImage } from "@/shared/components/SmartImage";
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from "@/components/ui/sheet";
import { Button } from "@/components/ui/button";
import { formatMoney } from "@/modules/cart/lib/cartEngine";
import { availabilityLabel, canAddToCart } from "@/modules/cart/lib/canAddToCart";
import type { NormalizedProduct } from "@/modules/medicine/services/medicine.service";
import type { StoreTheme } from "../lib/storeExperience";
import { useT } from "@/i18n/LanguageProvider";
import { packLine } from "@/modules/product/lib/productInfo";

/**
 * Quick view (storefront plan §8.6, wide screens only): the product's picture, price, pack and
 * availability in a side sheet, with "Add to cart" and a link to the full page. It shows only what
 * the list already loaded, so it needs no request of its own.
 */
export function StoreQuickView({
  medicine,
  onOpenChange,
  productHref,
  onAdd,
  theme,
}: {
  medicine: NormalizedProduct | null;
  onOpenChange: (open: boolean) => void;
  productHref: string;
  onAdd: () => void;
  theme: StoreTheme;
}) {
  const t = useT();
  return (
    <Sheet open={medicine != null} onOpenChange={onOpenChange}>
      <SheetContent side="right" className="w-full sm:max-w-md overflow-y-auto">
        {medicine && (
          <>
            <SheetHeader>
              <SheetTitle>{medicine.name}</SheetTitle>
              <SheetDescription>{[medicine.brand, packLine(medicine, t)].filter(Boolean).join(", ")}</SheetDescription>
            </SheetHeader>
            <div className="mt-4 aspect-square rounded-xl bg-muted/40 overflow-hidden">
              <SmartImage src={medicine.image} alt="" className="w-full h-full object-contain" sizes="448px" />
            </div>
            <p className="mt-4 text-2xl font-bold">{formatMoney(medicine.price, "INR")}</p>
            {medicine.mrp > medicine.price && (
              <p className="text-sm text-muted-foreground">
                MRP <s>{formatMoney(medicine.mrp, "INR")}</s>
              </p>
            )}
            <p className="mt-2 text-sm">{t(availabilityLabel(medicine).text)}</p>
            {medicine.rx && <p className="mt-1 text-sm">{t("Prescription needed")}</p>}
            <div className="mt-6 flex flex-wrap gap-3">
              {canAddToCart(medicine) && (
                <Button
                  className="rounded-full h-11 font-semibold"
                  style={{ background: theme.primary, color: theme.onPrimary }}
                  onClick={onAdd}
                >
                  {t("Add to cart")}
                </Button>
              )}
              <Link
                href={productHref}
                className="inline-flex h-11 items-center rounded-full border px-5 text-sm font-semibold"
                style={{ borderColor: theme.primary, color: theme.primary }}
              >
                {t("See full details")}
              </Link>
            </div>
          </>
        )}
      </SheetContent>
    </Sheet>
  );
}
