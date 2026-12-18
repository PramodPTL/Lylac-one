"use client";

import { SmartImage } from "@/shared/components/SmartImage";
import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { Heart, Minus, Plus, ShieldCheck, Star } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { isApiError } from "@/lib/api";
import { productKey, storePaths } from "@/lib/storeSlug";
import { getProduct, getRelated, isLowStock, listReviews } from "@/modules/medicine/services/medicine.service";
import { useStoreShell } from "./StoreShell";
import { StoreProductGrid } from "./StoreProductGrid";
import { StoreState } from "./StoreState";

// A product of this store at its own address, /<store>/product/<friendly URL>
// (plan module 4.3), so it opens again after a reload or from a shared link.
export function StoreProductPage({ segment }: { segment: string }) {
  const { store, theme, cart, wishlist, toggleWishlist } = useStoreShell();
  const key = productKey(segment);
  const product = useQuery({
    queryKey: ["store-product", store.code, key],
    queryFn: async () => {
      try {
        return await getProduct(key, store.code);
      } catch (error) {
        if (isApiError(error) && error.status === 404) return null;
        throw error;
      }
    },
    staleTime: 60_000,
  });
  const id = product.data?.id != null ? String(product.data.id) : "";
  const related = useQuery({
    queryKey: ["store-related", store.code, id],
    queryFn: () => getRelated(id, store.code),
    enabled: Boolean(id),
  });
  const reviews = useQuery({
    queryKey: ["store-reviews", store.code, id],
    queryFn: () => listReviews(id, store.code),
    enabled: Boolean(id),
  });

  if (product.isError)
    return (
      <main className="container py-10">
        <StoreState kind="error" theme={theme} title="We could not load this product." onRetry={() => product.refetch()} />
      </main>
    );
  if (product.isLoading)
    return (
      <main className="container py-10">
        <StoreState kind="loading" theme={theme} title="Loading product" />
      </main>
    );
  const medicine = product.data;
  if (!medicine)
    return (
      <main className="container py-10">
        <StoreState
          kind="empty"
          theme={theme}
          title={`${store.name} does not list this product.`}
          action={{ label: `Back to ${store.name}`, onClick: () => window.location.assign(storePaths.home(store.slug)) }}
        />
      </main>
    );

  const quantity = cart.cartQty(medicine.id);
  const wished = wishlist.includes(medicine.id);
  const details = [
    ["Composition", medicine.composition],
    ["Uses", medicine.uses],
    ["Dosage", medicine.dosage],
    ["Side effects", medicine.sideEffects],
  ].filter(([, value]) => value);
  const reviewList = reviews.data || [];

  return (
    <main className="container py-8">
      <nav aria-label="Breadcrumb" className="text-sm text-muted-foreground mb-4">
        <Link href={storePaths.home(store.slug)} className="hover:underline">
          {store.name}
        </Link>{" "}
        / <span className="text-foreground">{medicine.name}</span>
      </nav>
      <div className="grid md:grid-cols-2 gap-8">
        <div className="rounded-2xl bg-muted/40 overflow-hidden aspect-square flex items-center justify-center">
          {medicine.image ? (
            <SmartImage src={medicine.image} alt={medicine.name} className="w-full h-full object-contain" sizes="(min-width: 768px) 50vw, 100vw" priority />
          ) : (
            <span className="text-sm text-muted-foreground">No picture</span>
          )}
        </div>
        <div>
          <div className="flex items-start gap-2">
            <h1 className="text-2xl md:text-3xl font-extrabold">{medicine.name}</h1>
            {medicine.rx && <Badge variant="secondary">Rx</Badge>}
          </div>
          {(medicine.brand || medicine.pack) && (
            <p className="text-sm text-muted-foreground mt-1">
              {[medicine.brand, medicine.pack].filter(Boolean).join(" • ")}
            </p>
          )}
          <div className="flex items-baseline gap-3 mt-4">
            <span className="text-3xl font-extrabold" style={{ color: theme.primary }}>
              ₹{medicine.price}
            </span>
            {medicine.mrp > medicine.price && (
              <>
                <span className="text-muted-foreground line-through">₹{medicine.mrp}</span>
                <span className="text-sm font-semibold text-success">{medicine.discount}% off</span>
              </>
            )}
          </div>
          {medicine.rx && (
            <p className="mt-3 text-sm flex items-center gap-1.5">
              <ShieldCheck className="w-4 h-4" style={{ color: theme.primary }} />A valid prescription is needed for
              this medicine.
            </p>
          )}
          {!medicine.inStock && <p className="mt-3 text-sm font-semibold text-destructive">Out of stock</p>}
          {medicine.inStock && isLowStock(medicine.stock, store.lowStockThreshold) && (
            <p className="mt-3 text-sm font-semibold text-amber-800">Only a few left</p>
          )}
          <div className="mt-6 flex items-center gap-3">
            {quantity > 0 ? (
              <div className="flex items-center gap-2 rounded-full text-white" style={{ background: theme.primary, color: theme.onPrimary }}>
                <Button
                  size="icon"
                  variant="ghost"
                  className="rounded-full text-white"
                  aria-label="One less"
                  onClick={() => cart.addToCart(medicine, -1)}
                >
                  <Minus className="w-4 h-4" />
                </Button>
                <span className="font-bold min-w-6 text-center">{quantity}</span>
                <Button
                  size="icon"
                  variant="ghost"
                  className="rounded-full text-white"
                  aria-label="One more"
                  onClick={() => cart.addToCart(medicine, 1)}
                >
                  <Plus className="w-4 h-4" />
                </Button>
              </div>
            ) : (
              <Button
                size="lg"
                className="rounded-full text-white font-semibold"
                style={{ background: theme.primary, color: theme.onPrimary }}
                disabled={!medicine.inStock}
                onClick={() => cart.addToCart(medicine, 1)}
              >
                Add to cart
              </Button>
            )}
            <Button
              size="lg"
              variant="outline"
              className="rounded-full"
              aria-pressed={wished}
              onClick={() => toggleWishlist(medicine.id)}
            >
              <Heart className={`w-4 h-4 mr-2 ${wished ? "fill-current" : ""}`} />
              {wished ? "In wishlist" : "Wishlist"}
            </Button>
          </div>
          {details.length > 0 && (
            <dl className="mt-8 space-y-4">
              {details.map(([label, value]) => (
                <div key={label}>
                  <dt className="text-sm font-semibold">{label}</dt>
                  <dd className="text-sm text-muted-foreground mt-1 whitespace-pre-line">{value}</dd>
                </div>
              ))}
            </dl>
          )}
        </div>
      </div>

      {(related.data || []).length > 0 && (
        <section className="mt-12">
          <h2 className="text-xl font-bold mb-4">You may also need</h2>
          <StoreProductGrid items={(related.data || []).slice(0, 10)} />
        </section>
      )}

      {reviewList.length > 0 && (
        <section className="mt-12">
          <h2 className="text-xl font-bold mb-4">Reviews</h2>
          <ul className="space-y-3">
            {reviewList.map((review, index) => (
              <li key={review.id ?? index} className="rounded-xl border border-border p-4">
                {typeof review.rating === "number" && (
                  <div className="flex text-amber-500 mb-1" aria-label={`${review.rating} out of 5`}>
                    {Array.from({ length: Math.round(review.rating) }).map((_, star) => (
                      <Star key={star} className="w-4 h-4 fill-current" />
                    ))}
                  </div>
                )}
                {review.description && <p className="text-sm">{review.description}</p>}
                {review.customer?.firstName && (
                  <p className="text-xs text-muted-foreground mt-2">{review.customer.firstName}</p>
                )}
              </li>
            ))}
          </ul>
        </section>
      )}
    </main>
  );
}
