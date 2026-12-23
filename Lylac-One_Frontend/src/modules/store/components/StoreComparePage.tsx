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

/** The add button's words; its accessible name starts with them (WCAG 2.5.3). */
const addLabel = (inCart: number) => (inCart > 0 ? `In cart (${inCart})` : "Add to cart");

// This pharmacy's products side by side (customer frontend 5.1), at /<store>/compare. Only the
// store's own entries are shown (D17); rows hold real values only and mark where products differ.
export function StoreComparePage() {
  const { store, theme, cart } = useStoreShell();
  const compare = useStoreCompare(store.code);
  const { products, missing, loading, failed, retry } = useSavedProducts(compare.entries);

  if (!compare.entries.length) {
    return (
      <main className="container py-10">
        <h1 className="text-2xl font-extrabold mb-4">Compare products</h1>
        <StoreState
          kind="empty"
          theme={theme}
          title="Nothing to compare yet."
          detail={`Use "Compare" on up to 4 products of ${store.name}.`}
          action={{ label: `Back to ${store.name}`, onClick: () => window.location.assign(storePaths.home(store.slug)) }}
        />
      </main>
    );
  }
  if (failed && !products.length) {
    return (
      <main className="container py-10">
        <StoreState kind="error" theme={theme} title="We could not load the products to compare." onRetry={retry} />
      </main>
    );
  }
  if (loading && !products.length) {
    return (
      <main className="container py-10">
        <StoreState kind="loading" theme={theme} title="Loading products" />
      </main>
    );
  }
  const rows = compareRows(products);

  return (
    <main className="container py-8">
      <h1 className="text-2xl font-extrabold mb-1">Compare products</h1>
      <p className="text-sm text-muted-foreground mb-4">
        {products.length} {products.length === 1 ? "product" : "products"} from {store.name}. Rows marked
        &quot;Differs&quot; are not the same for every product.
      </p>
      {missing.length > 0 && (
        <div className="mb-4 rounded-xl border p-3 text-sm">
          {missing.length === 1 ? "One product is" : `${missing.length} products are`} no longer available at {store.name}.{" "}
          <button type="button" className="underline" onClick={() => missing.forEach((ref) => compare.remove(ref.id))}>
            Remove from compare
          </button>
        </div>
      )}
      {/* The table scrolls sideways inside its box on phones; the page itself does not. */}
      <div className="overflow-x-auto rounded-2xl border" role="region" aria-label="Comparison" tabIndex={0}>
        <table className="w-full border-separate border-spacing-0 text-sm">
          <caption className="sr-only">Products from {store.name} compared</caption>
          <thead>
            <tr>
              <th scope="col" className="sticky left-0 z-10 bg-background p-3 text-left align-bottom min-w-[120px]">
                Product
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
                      aria-label={`${addLabel(cart.cartQty(product.id))}: ${product.name}`}
                    >
                      {addLabel(cart.cartQty(product.id))}
                    </Button>
                    <Button
                      size="sm"
                      variant="outline"
                      className="rounded-full"
                      onClick={() => compare.remove(product.id)}
                      aria-label={`Remove ${product.name} from compare`}
                    >
                      Remove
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
                      Differs
                    </span>
                  )}
                </th>
                {row.values.map((value, index) => (
                  <td key={index} className={`p-3 align-top border-t whitespace-pre-line ${row.differs ? "font-semibold" : ""}`}>
                    {value || <span className="text-muted-foreground">Not given</span>}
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
