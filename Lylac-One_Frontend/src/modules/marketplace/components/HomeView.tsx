"use client";
import { viewingStore } from "@/lib/storeContext";
import Link from "next/link";
import { motion } from "framer-motion";
import {
  Upload,
  ArrowRight,
  Search,
  MapPin,
  ShieldCheck,
  ChevronRight,
  AlertTriangle, Sparkles } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import {
  StoreCard,
  MedicineCard,
  CategoryCard,
  HealthConcernCard,
  OfferCard,
} from "@/modules/store/components/Cards";
import {
  HEALTH_CONCERNS,
  OFFERS,
  SERVICES,
  ARTICLES,
} from "@/lib/constants/mockData";
import {
  useProducts,
  useLiveStore,
  useCategories,
  useNearbyStores,
} from "@/hooks/useCatalog";
import { STORE_CODE } from "@/lib/api";
import { useCallback, useEffect } from "react";
import { NamedIcon } from "@/shared/components/NamedIcon";
import { SmartImage } from "@/shared/components/SmartImage";
import { isScreenAvailable, previewScreensOn } from "@/lib/previewScreens";
import { useOpenCategory } from "@/modules/marketplace/hooks/useOpenCategory";
import { HomeBrandSections } from "@/modules/brand/components/HomeBrandSections";
import { BRAND_PAGES } from "@/modules/brand/lib/brandPaths";
import { RecentShopsSection } from "@/modules/shop-history/components/RecentShopsSection";
import type { LucideIcon } from "lucide-react";
import type { PickedLocation } from "@/modules/marketplace/location";
import type { ScreenProps } from "@/modules/marketplace/screenProps";
import type { ProductId } from "@/modules/saved/lib/savedItems";
import { useT } from "@/i18n/LanguageProvider";

export function HomeView({
  onNavigate,
  onAddToCart,
  cart,
  location,
  onOpenMedicine,
  onOpenStore,
  wishlist,
  toggleWishlist,
}: Pick<
  ScreenProps,
  "onNavigate" | "onAddToCart" | "cart" | "onOpenMedicine" | "onOpenStore" | "wishlist" | "toggleWishlist"
> & { location: PickedLocation | null }) {
  const t = useT();
  // Back on the marketplace: calls use the configured store again (plan module 2.4).
  useEffect(() => {
    viewingStore.set(null);
  }, []);
  const getQty = (id: ProductId) => cart.find((c) => String(c.id) === String(id))?.qty || 0;

  // LIVE backend data: the configured store's products
  const showSearch = useCallback(() => onNavigate("search"), [onNavigate]);
  const openCategory = useOpenCategory(showSearch);
  const liveProductsQ = useProducts({ count: 12 });
  const categoriesQ = useCategories(STORE_CODE);
  // Nearby pharmacies for the picked location only (plan module 2.8, ADR 0014). The query
  // waits until a location is picked; the configured store is not added to the list.
  const nearbyStoresQ = useNearbyStores(location);
  const pharmacies = nearbyStoresQ.data ?? [];

  const liveProducts = liveProductsQ.data?.products || [];
  // The store is named above its products, so it is asked for only when there are some.
  const liveStoreQ = useLiveStore(liveProducts.length ? STORE_CODE : null);
  const featuredMeds = liveProducts;
  const displayedCategories = (categoriesQ.data || []).slice(0, 8);

  return (
    <div className="pb-24 md:pb-0">
      {/* Smaller Hero */}
      <section className="relative overflow-hidden">
        <div className="gradient-hero text-white">
          <div className="container py-6 md:py-8">
            <div className="grid md:grid-cols-2 gap-6 items-center">
              <div>
                <motion.div
                  initial={{ opacity: 0, y: 10 }}
                  animate={{ opacity: 1, y: 0 }}
                >
                  <div className="inline-flex items-center gap-2 bg-white/15 backdrop-blur-sm px-3 py-1 rounded-full text-xs font-semibold mb-3">
                    <ShieldCheck className="w-3.5 h-3.5" /> {" "}{t("Order from your local pharmacy")}
                  </div>
                  <h1 className="text-2xl md:text-4xl font-extrabold leading-tight text-balance">
                    {t.rich("Your neighbourhood pharmacy, {online}", {
                      online: <span className="text-amber-200">{t("now online.")}</span>,
                    })}
                  </h1>

                  <p className="mt-2 text-white/90 max-w-lg text-sm md:text-base">
                    {t("Find pharmacies near you. Delivery, pickup and charges are set by each pharmacy.")}
                  </p>
                  <div className="mt-4 flex flex-col sm:flex-row gap-2">
                    <Button
                      onClick={() => onNavigate("search")}
                      className="bg-white text-primary dark:text-teal-700 hover:bg-white/95 font-semibold rounded-full h-11 px-5"
                    >
                      <Search className="w-4 h-4 mr-2" /> {" "}{t("Search Medicines")}
                    </Button>
                    {isScreenAvailable("upload") && (
                    <Button
                      onClick={() => onNavigate("upload")}
                      variant="outline"
                      className="border-white/40 bg-white/10 backdrop-blur-sm hover:bg-white/20 text-white rounded-full h-11 px-5"
                    >
                      <Upload className="w-4 h-4 mr-2" /> {" "}{t("Upload Prescription")}
                    </Button>
                    )}
                  </div>
                </motion.div>
              </div>
              <motion.div
                initial={{ opacity: 0, scale: 0.95 }}
                animate={{ opacity: 1, scale: 1 }}
                transition={{ delay: 0.1 }}
                className="hidden md:block"
              >
                <div className="relative h-52">
                  <SmartImage
                    src="https://images.pexels.com/photos/7460048/pexels-photo-7460048.jpeg?auto=compress&cs=tinysrgb&dpr=2&h=400&w=600"
                    alt={t("Medicines")}
                    className="relative rounded-2xl shadow-2xl w-full h-full object-cover"
                    sizes="50vw"
                    priority
                  />
                </div>
              </motion.div>
            </div>
          </div>
        </div>
      </section>
      <RecentShopsSection onOpenStore={onOpenStore} onSeeAll={() => onNavigate("recent-shops")} />
      {/* Nearby Pharmacies — MOVED TO TOP (primary action for hyperlocal marketplace) */}

      <SectionHeader
        title={
          location
            ? t("Choose a pharmacy near {value}", { value: t(location.label).split(",")[0] })
            : t("Find a pharmacy near you")
        }
        subtitle={
          !location
            ? t("Pick your area to see pharmacies within 10 km")
            : nearbyStoresQ.isSuccess
              ? t(pharmacies.length === 1 ? "{count} pharmacy within 10 km" : "{count} pharmacies within 10 km", { count: pharmacies.length })
              : t("Pharmacies within 10 km")
        }
        onSeeAll={() => onNavigate("all-pharmacies")}
      />
      <section className="container">
        {!location ? (
          <div className="py-10 text-center">
            <p className="text-sm text-muted-foreground">
              {t("Choose your area, or share your location, to see pharmacies near you.")}
            </p>
            <Button className="mt-3 rounded-full" onClick={() => onNavigate("location")}>
              <MapPin className="w-4 h-4 mr-2" /> {" "}{t("Choose location")}
            </Button>
          </div>
        ) : nearbyStoresQ.isLoading ? (
          <SkeletonRow count={4} />
        ) : nearbyStoresQ.isError ? (
          <ErrorBlock
            message={t("Couldn't load nearby pharmacies")}
            onRetry={() => nearbyStoresQ.refetch()}
          />
        ) : pharmacies.length === 0 ? (
          <div className="py-12 text-center text-sm text-muted-foreground">
            <p>{t("No pharmacy within 10 km of {label} has joined yet.", { label: t(location.label) })}</p>
            <p className="mt-3 text-base text-foreground">
              {t("Own a pharmacy here?")}{" "}
              <Link href={BRAND_PAGES.forPharmacies.path} className="font-semibold text-primary underline underline-offset-4">{t("Join us")}</Link>
            </p>
          </div>
        ) : (
          <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-4 gap-4">
            {pharmacies.slice(0, 6).map((p) => (
              <StoreCard
                key={p.id || p.slug || p.code}
                store={p}
                onClick={() => onOpenStore(p.slug || p.id || p.code)}
              />
            ))}
          </div>
        )}
      </section>
      {/* Categories */}
      <SectionHeader
        title={t("Shop by Category")}
        subtitle={
          displayedCategories.length
            ? t("Everything you need, organised")
            : t("Categories coming soon")
        }
        onSeeAll={() => onNavigate("categories")}
      />
      <section className="container">
        {displayedCategories.length === 0 ? (
          <EmptyBlock
            title={t("Categories unavailable")}
            message={t("The backend has no category data right now. Please check back later.")}
            icon={Search}
          />
        ) : (
          <div className="grid grid-cols-4 sm:grid-cols-6 md:grid-cols-8 gap-4">
            {displayedCategories.map((c) => (
              <CategoryCard
                key={c.id}
                category={{
                  ...c,
                  icon: "Pill",
                  color: "bg-blue-100 text-blue-600",
                }}
                onClick={() => openCategory(c.id)}
              />
            ))}
          </div>
        )}
      </section>
      {/* Health concerns are sample data and do not filter yet, so they show only with preview screens on (plan module 7.1). */}
      {previewScreensOn() && (
        <>
          {/* Health Concerns */}
        <SectionHeader
          title="Shop by Health Concern"
          subtitle="Solutions curated by doctors"
        />
        <section className="container">
          <div className="flex gap-3 overflow-x-auto no-scrollbar pb-2">
            {HEALTH_CONCERNS.map((h) => (
              <HealthConcernCard
                key={h.id}
                concern={h}
                onClick={() => onNavigate("search")}
              />
            ))}
          </div>
        </section>
        </>
      )}
      {/* Featured Medicines */}
      <SectionHeader
        title={t("Featured Medicines")}
        subtitle={
          liveProducts.length
            ? t("From {name}", { name: liveStoreQ.data?.name || t("nearby pharmacies") })
            : t("Medicines from local pharmacies")
        }
        onSeeAll={() => onNavigate("search")}
      />
      <section className="container">
        {liveProductsQ.isLoading ? (
          <SkeletonRow count={5} />
        ) : liveProductsQ.isError ? (
          <ErrorBlock
            message={t("Couldn't load medicines from the pharmacy API")}
            onRetry={() => liveProductsQ.refetch()}
          />
        ) : liveProducts.length === 0 ? (
          <div className="py-12 text-center text-sm text-muted-foreground">
            {t("No medicines are available in this store yet.")}
          </div>
        ) : (
          <>
            <div className="flex md:hidden gap-3 overflow-x-auto no-scrollbar pb-2">
              {featuredMeds.map((m) => (
                <MedicineCard
                  key={m.id}
                  medicine={m}
                  cartQty={getQty(m.id)}
                  onAdd={() => onAddToCart(m, 1)}
                  onInc={() => onAddToCart(m, 1)}
                  onDec={() => onAddToCart(m, -1)}
                  onClick={() => onOpenMedicine(m.id)}
                  wishlisted={wishlist?.includes(m.id)}
                  onToggleWish={() => toggleWishlist?.(m.id)}
                />
              ))}
            </div>
            <div className="hidden md:grid md:grid-cols-4 lg:grid-cols-5 gap-4">
              {featuredMeds.map((m) => (
                <MedicineCard
                  key={m.id}
                  medicine={m}
                  cartQty={getQty(m.id)}
                  onAdd={() => onAddToCart(m, 1)}
                  onInc={() => onAddToCart(m, 1)}
                  onDec={() => onAddToCart(m, -1)}
                  onClick={() => onOpenMedicine(m.id)}
                  wishlisted={wishlist?.includes(m.id)}
                  onToggleWish={() => toggleWishlist?.(m.id)}
                />
              ))}
            </div>
          </>
        )}
      </section>
      {/* Services, offers and articles are sample data, so they show only with preview screens on (plan module 7.1). */}
      {previewScreensOn() && (
        <>
          {/* Healthcare Services */}
        <SectionHeader title="Healthcare Services" subtitle="Beyond medicines" />
        <section className="container">
          <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3">
            {SERVICES.map((s) => {
              return (
                <Card
                  key={s.id}
                  className="p-4 hover:shadow-card transition cursor-pointer border-border"
                >
                  <div
                    className={`w-11 h-11 rounded-xl ${s.color} flex items-center justify-center mb-3`}
                  >
                    <NamedIcon name={s.icon} fallback={Sparkles} className="w-5 h-5" />
                  </div>
                  <div className="font-semibold text-sm">{s.name}</div>
                  <div className="text-xs text-muted-foreground mt-1">
                    {s.desc}
                  </div>
                </Card>
              );
            })}
          </div>
        </section>
        {/* Offers */}
        <SectionHeader title="Offers & Coupons" subtitle="Deals you'll love" />
        <section className="container">
          <div className="flex gap-3 overflow-x-auto no-scrollbar pb-2">
            {OFFERS.map((o) => (
              <OfferCard key={o.id} offer={o} />
            ))}
          </div>
        </section>
        {/* Health Articles */}
        <SectionHeader title="Health Articles" subtitle="From verified experts" />
        <section className="container pb-8">
          <div className="grid md:grid-cols-3 gap-4">
            {ARTICLES.map((a) => (
              <Card
                key={a.id}
                className="overflow-hidden hover:shadow-card transition cursor-pointer group"
              >
                <div className="h-40 overflow-hidden">
                  <SmartImage
                    src={a.image}
                    sizes="(min-width: 768px) 33vw, 100vw"
                    alt={a.title}
                    className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-500"
                  />
                </div>
                <div className="p-4">
                  <div className="flex items-center gap-2 text-xs text-muted-foreground mb-1.5">
                    <span className="px-2 py-0.5 rounded-full bg-accent text-primary font-semibold">
                      {a.category}
                    </span>
                    <span>{a.readTime} read</span>
                  </div>
                  <h4 className="font-semibold line-clamp-2">{a.title}</h4>
                  <button className="mt-2 text-sm text-primary font-semibold inline-flex items-center gap-1 group-hover:gap-2 transition-all">
                    Read More
                    <ArrowRight className="w-3.5 h-3.5" />
                  </button>
                </div>
              </Card>
            ))}
          </div>
        </section>
        </>
      )}
      {/* Lylac-One's own sections (brand site plan, module 5.1) */}
      <HomeBrandSections />
    </div>
  );
}

export function SectionHeader({
  title,
  subtitle,
  onSeeAll,
  pillLabel,
}: {
  title: string;
  subtitle: string;
  onSeeAll?: () => void;
  pillLabel?: string;
}) {
  const t = useT();
  return (
    <div className="container mt-8 mb-4 flex items-end justify-between gap-3">
      <div className="min-w-0">
        <div className="flex items-center gap-2">
          <h2 className="text-xl md:text-2xl font-bold tracking-tight">
            {title}
          </h2>
          {pillLabel && (
            <span className="text-[10px] font-bold uppercase tracking-wider text-primary bg-accent px-2 py-0.5 rounded-full inline-flex items-center gap-1">
              {pillLabel === "Live" && (
                <span className="w-1.5 h-1.5 rounded-full bg-success animate-pulse" />
              )}
              {pillLabel}
            </span>
          )}
        </div>
        {subtitle && (
          <p className="text-sm text-muted-foreground mt-0.5">{subtitle}</p>
        )}
      </div>
      {onSeeAll && (
        <button
          onClick={onSeeAll}
          className="shrink-0 whitespace-nowrap text-sm font-semibold text-primary hover:underline inline-flex items-center gap-1"
        >
          {t("See all")}{" "} <ChevronRight className="w-4 h-4" />
        </button>
      )}
    </div>
  );
}

// ============ Reusable state components ============
export function SkeletonRow({ count = 4 }) {
  return (
    <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-4 gap-4">
      {[...Array(count)].map((_, i) => (
        <div
          key={i}
          className="rounded-2xl overflow-hidden border border-border bg-card"
        >
          <div className="h-32 bg-muted animate-pulse" />
          <div className="p-3 space-y-2">
            <div className="h-4 bg-muted rounded animate-pulse w-3/4" />
            <div className="h-3 bg-muted rounded animate-pulse w-1/2" />
          </div>
        </div>
      ))}
    </div>
  );
}

export function ErrorBlock({ message, onRetry }: { message: string; onRetry?: () => void }) {
  const t = useT();
  return (
    <div className="rounded-2xl border border-destructive/30 bg-destructive/5 p-6 text-center">
      <AlertTriangle className="w-8 h-8 mx-auto text-destructive mb-2" />
      <div className="font-semibold">{message}</div>
      <div className="text-xs text-muted-foreground mt-1">
        {t("Please check your connection and try again.")}
      </div>
      {onRetry && (
        <Button
          variant="outline"
          onClick={onRetry}
          className="mt-3 rounded-full"
        >
          {t("Retry")}
        </Button>
      )}
    </div>
  );
}

export function EmptyBlock({ title, message, icon: Icon }: { title: string; message?: string; icon?: LucideIcon }) {
  return (
    <div className="rounded-2xl border border-border bg-muted/30 p-8 text-center">
      {Icon && <Icon className="w-8 h-8 mx-auto text-muted-foreground mb-2" />}
      <div className="font-semibold">{title}</div>
      {message && (
        <div className="text-xs text-muted-foreground mt-1">{message}</div>
      )}
    </div>
  );
}
