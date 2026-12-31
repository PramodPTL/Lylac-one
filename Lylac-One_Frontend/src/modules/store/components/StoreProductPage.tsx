"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { toast } from "sonner";
import { useQuery } from "@tanstack/react-query";
import { Heart, Minus, Plus, Scale, Share2, ShieldCheck } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { isApiError } from "@/lib/api";
import { productKey, storePaths } from "@/lib/storeSlug";
import { shareLink } from "@/lib/share";
import { recordRecent } from "@/modules/saved/lib/savedItems";
import { trackShopInteraction } from "@/modules/shop-history/lib/track";
import { getProduct, getRelated } from "@/modules/medicine/services/medicine.service";
import { useProductReviewPages } from "@/modules/reviews/hooks/useReviews";
import { useStorefrontFeatures } from "@/modules/offers/hooks/useOffers";
import { ReviewItem } from "@/modules/reviews/components/ReviewItem";
import { availabilityLabel } from "@/modules/cart/lib/canAddToCart";
import { formatMoney } from "@/modules/cart/lib/cartEngine";
import { useStoreShell } from "./StoreShell";
import { StoreProductGrid } from "./StoreProductGrid";
import { StoreState } from "./StoreState";
import { ProductGallery } from "./ProductGallery";
import { ManufacturerCard } from "@/modules/product/components/ManufacturerCard";
import { useStoreCompare } from "@/modules/product/hooks/useStoreCompare";
import { packLine, scheduleInfo, soldAsText } from "@/modules/product/lib/productInfo";
import { track } from "@/modules/analytics/lib/events";
import { useT } from "@/i18n/LanguageProvider";

// A product of this store at its own address, /<store>/product/<friendly URL>
// (plan module 4.3), so it opens again after a reload or from a shared link.
export function StoreProductPage({ segment }: { segment: string }) {
  const t = useT();
  const router = useRouter();
  const { store, theme, cart, wishlist, toggleWishlist } = useStoreShell();
  const compare = useStoreCompare(store.code);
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
  const together = useQuery({
    queryKey: ["store-bundled", store.code, id],
    queryFn: () => getRelated(id, store.code, "BUNDLED_ITEM"),
    enabled: Boolean(id),
  });
  // On phones a bar with the price and "Add to cart" stays at the bottom once the page's own button
  // has scrolled away (storefront plan §8.8), so there is only ever one such button in view.
  const buyBox = useRef<HTMLDivElement | null>(null);
  const [buyBoxGone, setBuyBoxGone] = useState(false);
  useEffect(() => {
    const node = buyBox.current;
    if (!node || typeof IntersectionObserver === "undefined") return;
    const observer = new IntersectionObserver(([entry]) => setBuyBoxGone(!entry.isIntersecting && entry.boundingClientRect.top < 0));
    observer.observe(node);
    return () => observer.disconnect();
  }, [id]);
  // reviews show only while the reviews switch is on, and then only those from delivered orders (R4)
  const features = useStorefrontFeatures();
  const reviews = useProductReviewPages(id, store.code);

  // A product opened from a link or a reload counts as viewed too.
  useEffect(() => {
    if (!id) return;
    recordRecent({ id: Number(id), storeCode: store.code });
    trackShopInteraction(store.code, "PRODUCT_VIEW");
    track(store.code, "PRODUCT_VIEW", id);
  }, [id, store.code]);

  if (product.isError)
    return (
      <main className="container py-10">
        <StoreState kind="error" theme={theme} title={t("We could not load this product.")} onRetry={() => product.refetch()} />
      </main>
    );
  if (product.isLoading)
    return (
      <main className="container py-10">
        <StoreState kind="loading" theme={theme} title={t("Loading product")} />
      </main>
    );
  const medicine = product.data;
  if (!medicine)
    return (
      <main className="container py-10">
        <StoreState
          kind="empty"
          theme={theme}
          title={t("{name} does not list this product.", { name: store.name })}
          action={{ label: t("Back to {name}", { name: store.name }), onClick: () => router.push(storePaths.home(store.slug)) }}
        />
      </main>
    );

  const quantity = cart.cartQty(medicine.id);
  const wished = wishlist.includes(medicine.id);
  const compared = compare.has(medicine.id);
  const availability = availabilityLabel(medicine, store.lowStockThreshold);
  const schedule = scheduleInfo(medicine.drugSchedule);
  // Rows of real values only (5.5): composition only when the store saved one apart from the
  // description; dosage and side effects stay out until the shop has real fields for them (D18).
  const description = medicine.description || "";
  const medicineInfo = [
    [t("Composition"), medicine.composition && medicine.composition !== description ? medicine.composition : ""],
    [t("Drug schedule"), schedule ? [t(schedule.label), schedule.explanation && t(schedule.explanation)].filter(Boolean).join(": ") : ""],
  ].filter(([, value]) => value);
  const uses = medicine.uses && medicine.uses !== description ? medicine.uses : "";
  const highlights = medicine.highlights || [];
  const specifications = medicine.specifications || [];
  const reviewList = reviews.reviews;

  return (
    <main className="container py-8">
      <nav aria-label={t("Breadcrumb")} className="text-sm text-muted-foreground mb-4">
        <Link href={storePaths.home(store.slug)} className="hover:underline">
          {store.name}
        </Link>{" "}
        / <span className="text-foreground">{medicine.name}</span>
      </nav>
      <div className="grid md:grid-cols-2 gap-8">
        <ProductGallery
          key={medicine.id}
          images={medicine.images?.length ? medicine.images : medicine.image ? [medicine.image] : []}
          name={medicine.name}
        />
        <div className="md:sticky md:top-24 md:self-start">
          <div className="flex items-start gap-2">
            <h1 className="text-2xl md:text-3xl font-extrabold">{medicine.name}</h1>
            {medicine.rx && <Badge variant="secondary">Rx</Badge>}
          </div>
          {(medicine.brand || packLine(medicine, t)) && (
            <p className="text-sm text-muted-foreground mt-1">
              {[medicine.brand, packLine(medicine, t)].filter(Boolean).join(" • ")}
            </p>
          )}
          <div className="flex items-baseline gap-3 mt-4">
            <span className="text-3xl font-extrabold" style={{ color: theme.primary }}>
              ₹{medicine.price}
            </span>
            {medicine.mrp > medicine.price && (
              <>
                <span className="text-muted-foreground line-through">₹{medicine.mrp}</span>
                <span className="text-sm font-semibold text-success">{t("{discount}% off", { discount: medicine.discount })}</span>
              </>
            )}
          </div>
          {medicine.rx && (
            <p className="mt-3 text-sm flex items-center gap-1.5">
              <ShieldCheck className="w-4 h-4" style={{ color: theme.primary }} />
              {t("This medicine needs a prescription. {name} may ask you for it.", { name: store.name })}
            </p>
          )}
          {/* One label for the same data everywhere (6.9); "In stock" is not repeated here. */}
          {availability.kind === "out_of_stock" || availability.kind === "not_sold_online" ? (
            <p className="mt-3 text-sm font-semibold text-destructive">{t(availability.text)}</p>
          ) : availability.kind === "few_left" ? (
            <p className="mt-3 text-sm font-semibold text-amber-800">{t(availability.text)}</p>
          ) : null}
          <div ref={buyBox} className="mt-6 flex flex-wrap items-center gap-3">
            {quantity > 0 ? (
              <div className="flex items-center gap-2 rounded-full text-white" style={{ background: theme.primary, color: theme.onPrimary }}>
                <Button
                  size="icon"
                  variant="ghost"
                  className="rounded-full text-white"
                  aria-label={t("One less")}
                  onClick={() => cart.addToCart(medicine, -1)}
                >
                  <Minus className="w-4 h-4" />
                </Button>
                <span className="font-bold min-w-6 text-center">{quantity}</span>
                <Button
                  size="icon"
                  variant="ghost"
                  className="rounded-full text-white"
                  aria-label={t("One more")}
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
                {t("Add to cart")}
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
              {t(wished ? "In wishlist" : "Wishlist")}
            </Button>
            <Button
              size="icon"
              variant="outline"
              className="rounded-full shrink-0"
              aria-label={t("Share this product")}
              onClick={async () => {
                const outcome = await shareLink(medicine.name, window.location.href);
                if (outcome === "copied") toast.success(t("Link copied"));
                if (outcome === "failed") toast.error(t("Could not share this page"));
              }}
            >
              <Share2 className="w-4 h-4" />
            </Button>
            <Button
              size="lg"
              variant="outline"
              className="rounded-full"
              aria-pressed={compared}
              onClick={() => compare.toggle(medicine.id)}
            >
              <Scale className="w-4 h-4 mr-2" />
              {t(compared ? "In compare" : "Compare")}
            </Button>
          </div>
          {compare.entries.length > 0 && (
            <p className="mt-3 text-sm">
              {t(compare.entries.length === 1 ? "{count} product to compare." : "{count} products to compare.", { count: compare.entries.length })}{" "}
              {compare.entries.length > 1 ? (
                <Link href={storePaths.compare(store.slug)} className="font-semibold underline">
                  {t("Compare now")}
                </Link>
              ) : (
                <span className="text-muted-foreground">{t("Add another product of {name} to compare.", { name: store.name })}</span>
              )}
            </p>
          )}
          {/* No pharmacy details saved: no claim either way (6.3). */}
          {!medicine.pharmacySaved && (
            <p className="mt-4 text-sm text-muted-foreground">
              {t("Ask {name} whether this medicine needs a prescription.", { name: store.name })}
            </p>
          )}
        </div>
      </div>

      <div className="mt-12 grid gap-8 md:grid-cols-2">
        {(medicineInfo.length > 0 || medicine.pharmacySaved) && (
          <section aria-labelledby="medicine-information">
            <h2 id="medicine-information" className="text-xl font-bold mb-3">
              {t("Medicine information")}
            </h2>
            <dl className="space-y-4">
              {medicine.pharmacySaved && (
                <div>
                  <dt className="text-sm font-semibold">{t("Prescription needed")}</dt>
                  <dd className="text-sm text-muted-foreground mt-1">
                    {medicine.rx ? t("Yes. {name} may ask you for the prescription.", { name: store.name }) : t("No")}
                  </dd>
                </div>
              )}
              {medicineInfo.map(([label, value]) => (
                <div key={label}>
                  <dt className="text-sm font-semibold">{label}</dt>
                  <dd className="text-sm text-muted-foreground mt-1 whitespace-pre-line">{value}</dd>
                </div>
              ))}
            </dl>
          </section>
        )}
        {(description || uses || highlights.length > 0) && (
          <section aria-labelledby="product-details">
            <h2 id="product-details" className="text-xl font-bold mb-3">
              {t("Product details")}
            </h2>
            {highlights.length > 0 && (
              <ul className="list-disc pl-5 space-y-1 text-sm mb-3">
                {highlights.map((point) => (
                  <li key={point}>{point}</li>
                ))}
              </ul>
            )}
            {description && <p className="text-sm text-muted-foreground whitespace-pre-line">{description}</p>}
            {uses && (
              <>
                <h3 className="text-sm font-semibold mt-4">{t("Uses")}</h3>
                <p className="text-sm text-muted-foreground mt-1 whitespace-pre-line">{uses}</p>
              </>
            )}
          </section>
        )}
        {specifications.length > 0 && (
          <section aria-labelledby="product-specifications">
            <h2 id="product-specifications" className="text-xl font-bold mb-3">
              {t("Specifications")}
            </h2>
            <table className="w-full text-sm">
              <tbody>
                {specifications.map((row) => (
                  <tr key={row.label} className="border-t">
                    <th scope="row" className="py-2 pr-4 text-left font-semibold align-top w-1/3">
                      {t(row.label)}
                    </th>
                    <td className="py-2 text-muted-foreground">{row.soldAs ? soldAsText(row.soldAs, t) : row.value}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
        )}
        <ManufacturerCard
          id={medicine.manufacturerId}
          code={medicine.manufacturerCode}
          storeCode={store.code}
          moreHref={`${storePaths.search(store.slug)}?brand=${encodeURIComponent(String(medicine.manufacturerId ?? ""))}`}
        />
      </div>

      {(related.data || []).length > 0 && (
        <section className="mt-12">
          <h2 className="text-xl font-bold mb-4">{t("Related products")}</h2>
          <StoreProductGrid items={(related.data || []).slice(0, 10)} />
        </section>
      )}

      {(together.data || []).length > 0 && (
        <section className="mt-12">
          <h2 className="text-xl font-bold mb-4">{t("Bought together")}</h2>
          <StoreProductGrid items={(together.data || []).slice(0, 10)} />
        </section>
      )}

      {features.reviews && reviewList.length > 0 && (
        <section className="mt-12" aria-labelledby="product-reviews">
          <h2 id="product-reviews" className="text-xl font-bold mb-4">{t("Reviews")}</h2>
          <ul className="space-y-3">
            {reviewList.map((review, index) => (
              <ReviewItem key={review.id ?? index} review={review} kind="product" storeCode={store.code} storeName={store.name} />
            ))}
          </ul>
          {reviews.hasMore && (
            <Button variant="outline" className="mt-4 h-11 rounded-full" disabled={reviews.loadingMore} onClick={() => reviews.more()}>
              {reviews.loadingMore ? t("Loading...") : t("Show more reviews")}
            </Button>
          )}
        </section>
      )}
      {buyBoxGone && quantity === 0 && medicine.inStock && (
        <div className="md:hidden fixed inset-x-0 bottom-0 z-40 border-t border-border bg-background/95 backdrop-blur px-4 py-3 flex items-center justify-between gap-3">
          <div className="min-w-0">
            <p className="text-sm font-semibold line-clamp-1">{medicine.name}</p>
            <p className="text-sm font-bold">{formatMoney(medicine.price, "INR")}</p>
          </div>
          <Button
            className="rounded-full h-11 font-semibold shrink-0"
            style={{ background: theme.primary, color: theme.onPrimary }}
            onClick={() => cart.addToCart(medicine, 1)}
          >
            {t("Add to cart")}
          </Button>
        </div>
      )}
    </main>
  );
}
