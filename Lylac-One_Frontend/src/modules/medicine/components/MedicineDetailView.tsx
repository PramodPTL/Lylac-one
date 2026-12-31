"use client";
import { SmartImage } from "@/shared/components/SmartImage";
import {
  ArrowLeft,
  Star,
  Info,
  AlertTriangle,
  Pill,
  Heart,
  Share2,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { Card } from "@/components/ui/card";
import { MedicineCard } from "../../store/components/Cards";
import { useProduct, useProducts } from "@/hooks/useCatalog";
import { useQuery } from "@tanstack/react-query";
import { getRelated, listReviews } from "@/modules/medicine/services/medicine.service";
import { toast } from "sonner";
import { shareLink } from "@/lib/share";
import { useEffect } from "react";
import { trackShopInteraction, viewedStoreCode } from "@/modules/shop-history/lib/track";
import type { ScreenProps, SavedProductInput } from "@/modules/marketplace/screenProps";
import type { ProductId } from "@/modules/saved/lib/savedItems";
import type { LucideIcon } from "lucide-react";
import { canAddOneMore, canAddToCart } from "@/modules/cart/lib/canAddToCart";
import { useT } from "@/i18n/LanguageProvider";

export function MedicineDetailView({
  medicineId,
  onBack,
  cart,
  onAddToCart,
  onNavigate,
  onOpenMedicine,
  wishlist,
  toggleWishlist,
  addToCompare,
  compare,
  storeCode,
}: ScreenProps & {
  medicineId: string | null;
  addToCompare: (product: SavedProductInput) => void;
  compare: ProductId[];
  storeCode?: string;
}) {
  const t = useT();
  // Keep product identity aligned with the server cart. When opened from a
  // store page, load that store's catalog and tag the medicine with its store
  // so the cart is created in the right store.
  const liveProductsQ = useProducts(
    storeCode ? { count: 30, store: storeCode } : { count: 30 },
  );
  const liveList = (liveProductsQ.data?.products || []).map((m) =>
    storeCode ? { ...m, storeCode } : m,
  );
  // The product itself is read by its id, so one that is not among the first products of
  // the list (for example a later search result) still opens.
  const productQ = useProduct(medicineId, storeCode);
  const loaded = productQ.data ? (storeCode ? { ...productQ.data, storeCode } : productQ.data) : null;
  const medicine = loaded ?? liveList.find((m) => String(m.id) === String(medicineId));
  const reviewsId = medicine ? String(medicine.id) : "";
  const productStore = medicine && "storeCode" in medicine ? String(medicine.storeCode) : undefined;
  useEffect(() => {
    if (reviewsId) trackShopInteraction(viewedStoreCode(productStore, storeCode), "PRODUCT_VIEW");
  }, [reviewsId, productStore, storeCode]);
  const reviewsQ = useQuery({
    queryKey: ["reviews", reviewsId, storeCode ?? null],
    queryFn: () => listReviews(reviewsId, storeCode),
    enabled: !!reviewsId,
  });
  const reviewList = reviewsQ.data ?? [];
  const qty = medicine ? cart.find((c) => String(c.id) === String(medicine.id))?.qty || 0 : 0;
  // Only what the pharmacy marked as related: the storefront suggests no substitutes.
  const relatedQ = useQuery({
    queryKey: ["related", reviewsId, storeCode ?? null],
    queryFn: () => getRelated(reviewsId, storeCode),
    enabled: !!reviewsId,
  });
  const related = (relatedQ.data ?? []).slice(0, 4).map((m) => (storeCode ? { ...m, storeCode } : m));
  const isWishlisted = medicine && wishlist?.includes(medicine.id);
  const inCompare = medicine && compare?.includes(medicine.id);

  if (!medicine && (productQ.isLoading || liveProductsQ.isLoading))
    return (
      <div className="container py-16 text-center">{t("Loading medicine...")}</div>
    );
  if (!medicine)
    return (
      <div className="container py-16 text-center">
        <h1 className="text-xl font-bold">{t("Medicine not found")}</h1>
        <Button onClick={onBack} className="mt-4 rounded-full">
          {t("Back to medicines")}
        </Button>
      </div>
    );

  return (
    <div className="pb-28 md:pb-8">
      <div className="sticky top-0 z-30 bg-background border-b border-border">
        <div className="container flex items-center justify-between py-3">
          <button aria-label={t("Back")}
            onClick={onBack}
            className="p-2 -ml-2 rounded-full hover:bg-muted"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <div className="flex items-center gap-1">
            <button
              onClick={() => toggleWishlist?.(medicine.id)}
              className="p-2 rounded-full hover:bg-muted"
              aria-label={t("Wishlist")}
            >
              <Heart
                className={`w-5 h-5 ${isWishlisted ? "fill-rose-500 text-rose-500" : ""}`}
              />
            </button>
            <button
              onClick={() => addToCompare?.(medicine.id)}
              className={`p-2 rounded-full hover:bg-muted ${inCompare ? "text-primary" : ""}`}
              aria-label={t("Compare")}
            >
              <svg
                width="20"
                height="20"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2"
                strokeLinecap="round"
                strokeLinejoin="round"
              >
                <path d="M3 6h18M3 12h18M3 18h18" />
              </svg>
            </button>
            <button
              aria-label={t("Share")}
              className="p-2 rounded-full hover:bg-muted"
              onClick={async () => {
                const outcome = await shareLink(medicine.name, window.location.href);
                if (outcome === "copied") toast.success(t("Link copied"));
                if (outcome === "failed") toast.error(t("Could not share this page"));
              }}
            >
              <Share2 className="w-5 h-5" />
            </button>
          </div>
        </div>
      </div>

      <div className="container py-6 grid md:grid-cols-2 gap-8">
        <div>
          <div className="aspect-square rounded-2xl bg-muted overflow-hidden shadow-soft">
            <SmartImage
              src={medicine.image}
              alt={medicine.name}
              className="w-full h-full object-cover"
              sizes="(min-width: 768px) 50vw, 100vw"
              priority
            />
          </div>
        </div>

        <div>
          {medicine.rx && (
            <Badge variant="secondary" className="mb-2 gap-1">
              <Pill className="w-3 h-3" /> {" "}{t("Prescription Required")}
            </Badge>
          )}
          <h1 className="text-2xl md:text-3xl font-bold tracking-tight">
            {medicine.name}
          </h1>
          <p className="text-muted-foreground mt-1">
            {t.rich("by {brand} • {manufacturer}", {
              brand: <span className="text-foreground font-medium">{medicine.brand}</span>,
              manufacturer: t(medicine.manufacturer),
            })}
          </p>

          {medicine.rating != null && (
            <div className="flex items-center gap-3 mt-3">
              <div className="flex items-center gap-1 bg-success/10 px-2 py-0.5 rounded text-success text-sm font-semibold">
                <Star className="w-3.5 h-3.5 fill-current" aria-hidden /> {medicine.rating}
              </div>
              <span className="text-sm text-muted-foreground">
                {t("{value} reviews", { value: medicine.reviews.toLocaleString() })}
              </span>
            </div>
          )}

          <div className="mt-4 p-4 rounded-2xl border border-border bg-accent/30">
            <div className="flex items-baseline gap-3">
              <span className="text-3xl font-extrabold">₹{medicine.price}</span>
              {medicine.mrp > medicine.price && (
                <>
                  <span className="text-muted-foreground line-through">
                    ₹{medicine.mrp}
                  </span>
                  <Badge className="bg-success text-white">
                    {t("{discount}% OFF", { discount: medicine.discount })}
                  </Badge>
                </>
              )}
            </div>
            <div className="text-sm text-muted-foreground mt-1">
              {medicine.pack}
            </div>
          </div>

          <p className="mt-4 text-sm text-muted-foreground">
            {t("Ask the pharmacy whether this medicine needs a prescription.")}
          </p>

        </div>
      </div>

      <div className="container mt-8">
        <Tabs defaultValue="uses">
          <TabsList className="w-full justify-start overflow-x-auto no-scrollbar h-auto bg-transparent border-b border-border rounded-none p-0">
            {[
              { v: "uses", l: t("Uses") },
              { v: "composition", l: t("Composition") },
              { v: "dosage", l: t("Dosage") },
              { v: "side", l: t("Side Effects") },
              { v: "reviews", l: t("Reviews") },
            ].map((t) => (
              <TabsTrigger
                key={t.v}
                value={t.v}
                className="rounded-none border-b-2 border-transparent data-[state=active]:border-primary data-[state=active]:bg-transparent px-4 py-3 font-semibold text-sm"
              >
                {t.l}
              </TabsTrigger>
            ))}
          </TabsList>
          <TabsContent value="uses" className="pt-4">
            <InfoBlock icon={Info} title={t("Medical Uses")} text={medicine.uses} />
          </TabsContent>
          <TabsContent value="composition" className="pt-4">
            <InfoBlock
              icon={Pill}
              title={t("Active Ingredients")}
              text={medicine.composition}
            />
          </TabsContent>
          <TabsContent value="dosage" className="pt-4">
            <InfoBlock
              icon={Info}
              title={t("Recommended Dosage")}
              text={medicine.dosage}
            />
          </TabsContent>
          <TabsContent value="side" className="pt-4">
            <InfoBlock
              icon={AlertTriangle}
              title={t("Possible Side Effects")}
              text={medicine.sideEffects}
              tone="warning"
            />
          </TabsContent>
          <TabsContent value="reviews" className="pt-4">
            <div className="grid gap-3">
              {reviewList.length === 0 && (
                <p className="text-sm text-muted-foreground">{t("No reviews yet.")}</p>
              )}
              {reviewList.map((review, index) => (
                <Card key={review.id ?? index} className="p-4">
                  <div className="flex items-center justify-between">
                    <div className="font-semibold text-sm">{review.firstName}</div>
                    {typeof review.rating === "number" && (
                      <div className="flex items-center gap-0.5 text-amber-500" role="img" aria-label={t("{rating} out of 5", { rating: review.rating })}>
                        {Array.from({ length: Math.round(review.rating) }).map((_, star) => (
                          <Star key={star} className="w-3.5 h-3.5 fill-current" />
                        ))}
                      </div>
                    )}
                  </div>
                  {review.text && <p className="text-sm text-muted-foreground mt-1">{review.text}</p>}
                </Card>
              ))}
            </div>
          </TabsContent>
        </Tabs>
      </div>

      {related.length > 0 && (
      <div className="container mt-10">
        <h3 className="text-xl font-bold mb-4">{t("Related products")}</h3>
        <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
          {related.map((m) => (
            <MedicineCard
              key={m.id}
              medicine={m}
              onClick={() => onOpenMedicine(m.id, storeCode)}
              onAdd={() => onAddToCart(m, 1)}
              cartQty={cart.find((c) => String(c.id) === String(m.id))?.qty || 0}
              onInc={() => onAddToCart(m, 1)}
              onDec={() => onAddToCart(m, -1)}
            />
          ))}
        </div>
      </div>
      )}

      {/* Sticky bottom bar */}
      <div className="fixed bottom-16 md:bottom-0 inset-x-0 z-30 bg-background border-t border-border p-3 shadow-lg">
        <div className="container flex items-center gap-3">
          <div className="flex-1">
            <div className="text-xs text-muted-foreground">{t("Total")}</div>
            <div className="text-lg font-bold">
              ₹{medicine.price}{" "}
              {medicine.mrp > medicine.price && (
                <span className="text-xs text-muted-foreground line-through font-normal">
                  ₹{medicine.mrp}
                </span>
              )}
            </div>
          </div>
          {qty > 0 ? (
            <>
              <div className="flex items-center gap-2 bg-primary text-primary-foreground rounded-full px-1">
                <button
                  onClick={() => onAddToCart(medicine, -1)}
                  aria-label={t("One less")}
                  className="p-2"
                >
                  −
                </button>
                <span className="font-bold min-w-[24px] text-center" aria-live="polite">
                  {qty}
                </span>
                <button
                  onClick={() => onAddToCart(medicine, 1)}
                  disabled={!canAddOneMore(medicine, qty)}
                  aria-label={canAddOneMore(medicine, qty) ? t("Increase quantity") : t("Increase quantity (no more in stock)")}
                  className="p-2 disabled:opacity-50 disabled:cursor-not-allowed"
                >
                  +
                </button>
              </div>
              <Button
                size="lg"
                onClick={() => onNavigate("cart")}
                className="rounded-full flex-1 bg-secondary hover:bg-secondary/90"
              >
                {t("Go to Cart")}
              </Button>
            </>
          ) : !canAddToCart(medicine) ? (
            <Button size="lg" variant="outline" disabled className="rounded-full flex-1">
              {t("Out of stock")}
            </Button>
          ) : (
            <>
              <Button
                size="lg"
                variant="outline"
                onClick={() => onAddToCart(medicine, 1)}
                className="rounded-full border-primary text-primary flex-1"
              >
                {t("Add to Cart")}
              </Button>
              <Button
                size="lg"
                onClick={() => {
                  onAddToCart(medicine, 1);
                  onNavigate("cart");
                }}
                className="rounded-full bg-secondary hover:bg-secondary/90 flex-1"
              >
                {t("Buy Now")}
              </Button>
            </>
          )}
        </div>
      </div>
    </div>
  );
}

function InfoBlock({ icon: Icon, title, text, tone = "default" }: { icon: LucideIcon; title: string; text: string; tone?: string }) {
  const t = useT();
  return (
    <div
      className={`p-4 rounded-2xl border ${tone === "warning" ? "border-amber-200 bg-amber-50" : "border-border bg-muted/30"}`}
    >
      <div className="flex items-center gap-2 font-semibold text-sm mb-2">
        <Icon
          className={`w-4 h-4 ${tone === "warning" ? "text-amber-600" : "text-primary"}`}
        />
        {title}
      </div>
      <p className="text-sm text-muted-foreground leading-relaxed">
        {text || t("The pharmacy has not added this yet. Ask the pharmacist before use.")}
      </p>
    </div>
  );
}
