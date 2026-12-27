"use client";

import Link from "next/link";
import { Button } from "@/components/ui/button";
import { productSegment, storePaths } from "@/lib/storeSlug";
import { SmartImage } from "@/shared/components/SmartImage";
import { useSavedProducts } from "@/modules/saved/hooks/useSavedProducts";
import { compareRows } from "@/modules/product/lib/compare";
import { useStoreCompare } from "@/modules/product/hooks/useStoreCompare";
import { useStoreShell } from "./StoreShell";
import { StoreState } from "./StoreState";
import { useT } from "@/i18n/LanguageProvider";
import { type Translate } from "@/i18n/translate";

/** The add button's words; its accessible name starts with them (WCAG 2.5.3). */
const addLabel = (inCart: number, t: Translate) => (inCart > 0 ? t("In cart ({count})", { count: inCart }) : t("Add to cart"));

// This pharmacy's products side by side (customer frontend 5.1), at /<store>/compare. Only the
// store's own entries are shown (D17); rows hold real values only and mark where products differ.
export function StoreComparePage() {
  const t = useT();
  const { store, theme, cart } = useStoreShell();
  const compare = useStoreCompare(store.code);
  const { products, missing, loading, failed, retry } = useSavedProducts(compare.entries);

  if (!compare.entries.length) {
    return (
      <main className="container py-10">
        <h1 className="text-2xl font-extrabold mb-4">{t("Compare products")}</h1>
        <StoreState
          kind="empty"
          theme={theme}
          title={t("Nothing to compare yet.")}
          detail={t("Use \"Compare\" on up to 4 products of {name}.", { name: store.name })}
          action={{ label: t("Back to {name}", { name: store.name }), onClick: () => window.location.assign(storePaths.home(store.slug)) }}
        />
      </main>
    );
  }
  if (failed && !products.length) {
    return (
      <main className="container py-10">
        <StoreState kind="error" theme={theme} title={t("We could not load the products to compare.")} onRetry={retry} />
      </main>
    );
  }
  if (loading && !products.length) {
    return (
      <main className="container py-10">
        <StoreState kind="loading" theme={theme} title={t("Loading products")} />
      </main>
    );
  }
  const rows = compareRows(products, t);

  return (
    <main className="container py-8">
      <h1 className="text-2xl font-extrabold mb-1">{t("Compare products")}</h1>
      <p className="text-sm text-muted-foreground mb-4">
        {t(products.length === 1 ? "{count} product from {name}. Rows marked \"Differs\" are not the same for every product." : "{count} products from {name}. Rows marked \"Differs\" are not the same for every product.", { count: products.length, name: store.name })}
      </p>
      {missing.length > 0 && (
        <div className="mb-4 rounded-xl border p-3 text-sm">
          {missing.length === 1
            ? t("One product is no longer available at {name}.", { name: store.name })
            : t("{count} products are no longer available at {name}.", { count: missing.length, name: store.name })}{" "}
          <button type="button" className="underline" onClick={() => missing.forEach((ref) => compare.remove(ref.id))}>
            {t("Remove from compare")}
          </button>
        </div>
      )}
      {/* The table scrolls sideways inside its box on phones; the page itself does not. */}
      <div className="overflow-x-auto rounded-2xl border" role="region" aria-label={t("Comparison")} tabIndex={0}>
        <table className="w-full border-separate border-spacing-0 text-sm">
          <caption className="sr-only">{t("Products from {name} compared", { name: store.name })}</caption>
          <thead>
            <tr>
              <th scope="col" className="sticky left-0 z-10 bg-background p-3 text-left align-bottom min-w-[120px]">
                {t("Product")}
              </th>
              {products.map((product) => (
                <th key={product.id} scope="col" className="p-3 align-top min-w-[180px] text-left font-normal">
                  <div className="aspect-square w-20 rounded-lg overflow-hidden bg-muted/40 mb-2">
                    <SmartImage src={product.image} alt="" className="w-full h-full object-cover" sizes="80px" />
                  </div>
                  <Link href={storePaths.product(store.slug, productSegment(product))} className="font-semibold hover:underline">
                    {product.name}
                  </Link>
                  <div className="mt-2 flex flex-wrap gap-2">
                    <Button
                      size="sm"
                      className="rounded-full"
                      style={{ background: theme.primary, color: theme.onPrimary }}
                      disabled={!product.inStock}
                      onClick={() => cart.addToCart(product, 1)}
                      aria-label={`${addLabel(cart.cartQty(product.id), t)}: ${product.name}`}
                    >
                      {addLabel(cart.cartQty(product.id), t)}
                    </Button>
                    <Button
                      size="sm"
                      variant="outline"
                      className="rounded-full"
                      onClick={() => compare.remove(product.id)}
                      aria-label={t("Remove {name} from compare", { name: product.name })}
                    >
                      {t("Remove")}
                    </Button>
                  </div>
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {rows.map((row) => (
              <tr key={row.label}>
                <th scope="row" className="sticky left-0 z-10 bg-background p-3 text-left align-top border-t">
                  {row.label}
                  {row.differs && products.length > 1 && (
                    <span className="block text-xs font-normal" style={{ color: theme.primary }}>
                      {t("Differs")}
                    </span>
                  )}
                </th>
                {row.values.map((value, index) => (
                  <td key={index} className={`p-3 align-top border-t whitespace-pre-line ${row.differs ? "font-semibold" : ""}`}>
                    {value || <span className="text-muted-foreground">{t("Not given")}</span>}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </main>
  );
}
