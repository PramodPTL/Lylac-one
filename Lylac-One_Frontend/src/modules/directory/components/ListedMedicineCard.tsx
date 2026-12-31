import Link from "next/link";
import type { Translate } from "@/i18n/translate";
import { productSegment, storePaths } from "@/lib/storeSlug";
import { availabilityLabel } from "@/modules/cart/lib/canAddToCart";
import { SmartImage } from "@/shared/components/SmartImage";
import type { ListedProduct } from "../services/directory.service";

/** One product and the pharmacy that sells it; the card opens it in that pharmacy's store. */
export function ListedMedicineCard({ item: { store, product }, t }: { item: ListedProduct; t: Translate }) {
  const detail = [product.brand, product.pack].filter(Boolean).join(" • ");
  return (
    <li className="relative flex flex-col overflow-hidden rounded-xl border bg-card transition hover:shadow-card">
      <div className="aspect-square w-full bg-muted">
        <SmartImage src={product.image} alt="" className="h-full w-full object-cover" sizes="(min-width: 1024px) 20vw, (min-width: 640px) 33vw, 50vw" />
      </div>
      <div className="flex flex-1 flex-col gap-1 p-3">
        <h2 className="line-clamp-2 text-sm font-semibold">
          <Link href={storePaths.product(store.slug, productSegment(product))} className="after:absolute after:inset-0 hover:underline">
            {t(product.name)}
          </Link>
        </h2>
        {detail && <p className="truncate text-xs text-muted-foreground">{detail}</p>}
        <p className="flex flex-wrap items-baseline gap-x-2">
          <span className="font-bold">₹{product.price}</span>
          {product.mrp > product.price && (
            <>
              <span className="text-xs text-muted-foreground line-through"><span className="sr-only">{t("MRP")} </span>₹{product.mrp}</span>
              <span className="text-xs font-semibold">{t("{discount}% off", { discount: product.discount })}</span>
            </>
          )}
        </p>
        <p className="text-xs">{t(availabilityLabel(product).text)}</p>
        <p className="mt-auto border-t pt-2 text-xs">
          <span className="text-muted-foreground">{t("Sold by")} </span>
          <span className="font-semibold">{store.name}</span>
          {store.city && <span className="text-muted-foreground">, {store.city}</span>}
        </p>
        {!store.acceptingOrders && <p className="text-xs">{t("This pharmacy is not accepting orders right now")}</p>}
      </div>
    </li>
  );
}
