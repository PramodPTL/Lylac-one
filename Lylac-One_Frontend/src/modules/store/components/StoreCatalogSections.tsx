"use client";

import { StoreImage } from "./StoreImage";
import { useState } from "react";
import { motion } from "framer-motion";
import {
  Award,
  ChevronRight,
  ShieldCheck,
  Star,
  Truck,
  Upload, Pill
} from "lucide-react";
import { NamedIcon } from "@/shared/components/NamedIcon";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { MedicineCard } from "./Cards";
import { StoreState } from "./StoreState";
import type { NormalizedCategory, NormalizedProduct } from "@/modules/medicine/services/medicine.service";
import type { ProductId } from "@/modules/saved/lib/savedItems";
import { parseSectionSettings } from "../lib/storeExperience";
import { isScreenAvailable } from "@/lib/previewScreens";
import type { ConfigRecord, StoreBrand, StoreDetails, StoreInfo, StoreTheme } from "../lib/storeExperience";

// What every product row needs to draw cards and act on them.
interface ProductHandlers {
  theme: StoreTheme;
  cartQty: (id: ProductId) => number;
  onOpenMedicine: (medicine: NormalizedProduct) => void;
  onAddToCart: (medicine: NormalizedProduct, delta: number) => void;
  wishlist: ProductId[];
  onToggleWishlist: (id: ProductId) => void;
}

// An offer the store set up in its configuration (see buildStoreExperience).
interface StoreOffer {
  title?: string;
  subtitle?: string;
  code?: string;
  color?: string;
}

type CategoryWithIcon = NormalizedCategory & { icon?: string | null };

interface StoreCatalogSectionsProps extends ProductHandlers {
  store: StoreInfo;
  brand: StoreBrand;
  details: StoreDetails;
  products: NormalizedProduct[];
  categories?: CategoryWithIcon[];
  offers?: StoreOffer[];
  onScroll: (id: string) => void;
  onOpenCategory?: (category: NormalizedCategory) => void;
  productsState?: "ready" | "loading" | "error";
  onRetryProducts?: () => void;
  /** The products the pharmacy put in its featured group. */
  featuredProducts?: NormalizedProduct[];
  /** True when `children` already show every product of the home list. */
  catalogueCovered?: boolean;
  /** Further product sections, shown after the catalogue. */
  children?: React.ReactNode;
}

export function StoreCatalogSections({
  store,
  brand,
  details,
  theme,
  products,
  categories = [],
  offers = [],
  cartQty,
  onOpenMedicine,
  onAddToCart,
  wishlist,
  onToggleWishlist,
  onScroll,
  onOpenCategory,
  productsState = "ready",
  onRetryProducts,
  featuredProducts = [],
  catalogueCovered = false,
  children,
}: StoreCatalogSectionsProps) {
  // A picture that cannot be loaded is treated as no picture, so the layout closes up.
  const [failedImage, setFailedImage] = useState<string | null>(null);
  // Real data only (plan module 4.6): sections show what the store's catalogue holds and
  // nothing else, so there are no sample categories, offers or made-up product groups.
  const featured = products.slice(0, 10);
  const visibleCategories = categories;
  const homepageSections: ConfigRecord[] = store.content?.homepageSections || [];
  const heroSection = homepageSections.find(
    (section) => section.sectionType?.toUpperCase() === "HERO",
  );
  const heroConfiguration = parseSectionSettings(heroSection?.configuration);
  const bannerSections = homepageSections.filter((section) =>
    ["BANNER", "IMAGE"].includes(section.sectionType?.toUpperCase() ?? ""),
  );
  const visibleOffers = offers;

  const heroImage = brand.heroImage === failedImage ? null : brand.heroImage;
  return (
    <>
      <section
        id="home"
        className="relative overflow-hidden text-white"
        style={{ background: theme.hero, color: theme.onHero }}
      >
        {/* Without a picture the banner stays short, so products show sooner. */}
        <div
          className={`container relative z-10 gap-8 items-center ${
            heroImage ? "grid py-10 md:py-16 md:grid-cols-2" : "py-7 md:py-9"
          }`}
        >
          <motion.div
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
          >
            <div className="inline-flex items-center gap-2 bg-white/15 backdrop-blur-sm px-3 py-1 rounded-full text-xs font-semibold mb-4">
              <Award className="w-3.5 h-3.5" />{" "}
              {brand.yearsInBusiness > 0
                ? `${brand.yearsInBusiness} years of trust`
                : brand.established
                  ? `Serving since ${brand.established}`
                  : "Your neighborhood pharmacy"}
            </div>
            <h1
              className={`text-3xl font-extrabold leading-tight text-balance ${heroImage ? "md:text-5xl" : "md:text-4xl"}`}
            >
              {brand.slogan}
            </h1>
            <p className="mt-3 text-white/90 md:text-lg max-w-lg">
              {brand.tagline}
            </p>
            <div className="mt-6 flex flex-wrap gap-3">
              {heroConfiguration.showCTA !== false && (
                <Button
                  size="lg"
                  onClick={() => onScroll("medicines")}
                  className="rounded-full h-12 px-6 font-bold bg-white text-black hover:bg-white/95"
                  style={{ color: theme.primary }}
                >
                  {heroConfiguration.ctaText || "Shop Medicines"}{" "}
                  <ChevronRight className="w-4 h-4 ml-1" />
                </Button>
              )}
              {isScreenAvailable("upload") && heroConfiguration.showPrescriptionCTA !== false && (
                <Button
                  size="lg"
                  onClick={() => onScroll("rx-upload")}
                  variant="outline"
                  className="rounded-full h-12 px-6 border-white/40 bg-white/10 backdrop-blur-sm hover:bg-white/20 text-white"
                >
                  <Upload className="w-4 h-4 mr-2" /> Upload Prescription
                </Button>
              )}
            </div>
            <div className="mt-6 flex flex-wrap gap-x-6 gap-y-2 text-sm">
              <span className="flex items-center gap-1.5">
                <ShieldCheck className="w-4 h-4" />{" "}
                {brand.licenseNo ? "Licensed Pharmacy" : "Local Pharmacy"}
              </span>
              <span className="flex items-center gap-1.5">
                <Truck className="w-4 h-4" /> Delivery {details.avgDelivery}
              </span>
              {typeof store.rating === "number" && typeof store.reviews === "number" && (
                <span className="flex items-center gap-1.5">
                  <Star className="w-4 h-4" /> {store.rating} ★ (
                  {store.reviews.toLocaleString()} reviews)
                </span>
              )}
            </div>
          </motion.div>
          {heroImage && (
          <motion.div
            initial={{ opacity: 0, scale: 0.95 }}
            animate={{ opacity: 1, scale: 1 }}
            className="hidden md:block"
          >
            <StoreImage
              src={heroImage}
              alt={store.name}
              className="rounded-3xl shadow-2xl w-full h-80 object-cover"
              onFail={() => setFailedImage(heroImage)}
            />
          </motion.div>
          )}
        </div>
      </section>

      {visibleOffers.length > 0 && (
        <section id="offers" className="container mt-10">
        <SectionTitle
          theme={theme}
          title="Featured Offers"
          subtitle={`Exclusive at ${store.name}`}
        />
        <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {visibleOffers.map((offer) => (
            <Card
              key={offer.code || offer.title}
              className="p-5 text-white"
              style={{ background: offer.color || theme.primary }}
            >
              <div className="text-xs uppercase font-bold opacity-90">
                Store Offer
              </div>
              <div className="text-xl font-extrabold mt-1">{offer.title}</div>
              <div className="text-sm opacity-90 mt-1">{offer.subtitle}</div>
              {offer.code && (
                <div className="mt-3 inline-flex bg-white/20 px-2.5 py-1 rounded-full text-xs font-bold">
                  CODE: {offer.code}
                </div>
              )}
            </Card>
          ))}
        </div>
        </section>
      )}

      {bannerSections.map((section) => (
        <section
          key={section.id || `${section.sectionType}-${section.displayOrder}`}
          className="container mt-10"
        >
          <div
            className="overflow-hidden grid md:grid-cols-2 items-center"
            style={{
              background: theme.accent,
              borderRadius: theme.borderRadius,
            }}
          >
            <div className="p-6 md:p-10">
              <h2 className="text-2xl md:text-3xl font-extrabold">
                {section.title}
              </h2>
              {section.subtitle && (
                <p className="mt-2 text-muted-foreground">{section.subtitle}</p>
              )}
              {section.content && (
                <p className="mt-3 text-sm leading-relaxed">{section.content}</p>
              )}
              {parseSectionSettings(section.configuration).ctaText && (
                <Button
                  className="mt-5 rounded-full text-white"
                  style={{ background: theme.primary, color: theme.onPrimary }}
                  onClick={() => onScroll("contact")}
                >
                  {parseSectionSettings(section.configuration).ctaText}
                </Button>
              )}
            </div>
            {section.imageUrl && (
              <img
                src={section.imageUrl}
                loading="lazy"
                alt={section.title || store.name}
                className="h-56 md:h-full min-h-56 w-full object-cover"
                onError={(event) => {
                  event.currentTarget.style.display = "none";
                }}
              />
            )}
          </div>
        </section>
      ))}

      {visibleCategories.length > 0 && (
      <section id="categories" className="container mt-12">
        <SectionTitle
          theme={theme}
          title="Shop by Category"
          subtitle={`Curated for ${store.name} customers`}
        />
        <div className="grid grid-cols-4 md:grid-cols-6 lg:grid-cols-8 gap-4">
          {visibleCategories.slice(0, 8).map((category) => {
            return (
              <button
                key={category.id}
                onClick={() =>
                  onOpenCategory ? onOpenCategory(category) : onScroll("medicines")
                }
                className="flex flex-col items-center gap-2 group"
              >
                <div
                  className="w-16 h-16 md:w-20 md:h-20 rounded-2xl flex items-center justify-center shadow-soft group-hover:scale-105 transition"
                  style={{ background: theme.accent, color: theme.primary }}
                >
                  <NamedIcon name={category.icon} fallback={Pill} className="w-7 h-7 md:w-8 md:h-8" />
                </div>
                <span className="text-xs md:text-sm font-medium text-center leading-tight">
                  {category.name}
                </span>
              </button>
            );
          })}
        </div>
      </section>
      )}

      <ProductSection
        title="Featured products"
        subtitle={`Picked by ${store.name}`}
        items={featuredProducts}
        theme={theme}
        cartQty={cartQty}
        onOpenMedicine={onOpenMedicine}
        onAddToCart={onAddToCart}
        wishlist={wishlist}
        onToggleWishlist={onToggleWishlist}
      />

      {/* The category rows below already hold the whole list, so they take its place (and its
          address, for the "Medicines" links). */}
      {catalogueCovered ? (
        <div id="medicines">{children}</div>
      ) : (
        <>
          {productsState !== "ready" || featured.length === 0 ? (
        <section id="medicines" className="container mt-12">
          <SectionTitle theme={theme} title={`Shop at ${store.name}`} subtitle={undefined} />
          <StoreState
            kind={productsState === "ready" ? "empty" : productsState === "error" ? "error" : "loading"}
            theme={theme}
            title={
              productsState === "error"
                ? "We could not load this pharmacy's products."
                : productsState === "loading"
                  ? "Loading products"
                  : `${store.name} has no products listed yet.`
            }
            onRetry={onRetryProducts}
          />
        </section>
      ) : (
        <ProductSection
          id="medicines"
          title={`Shop at ${store.name}`}
          subtitle="Products from this pharmacy's catalogue"
          items={featured}
          theme={theme}
          cartQty={cartQty}
          onOpenMedicine={onOpenMedicine}
          onAddToCart={onAddToCart}
          wishlist={wishlist}
          onToggleWishlist={onToggleWishlist}
        />
      )}
          {children}
        </>
      )}

      {/* Prescription upload has no backend yet (plan module 7.1), so it is not offered. */}
      {isScreenAvailable("upload") && (
      <section id="rx-upload" className="container mt-14">
        <div
          className="rounded-3xl p-6 md:p-10 grid md:grid-cols-2 gap-6 items-center"
          style={{ background: theme.accent }}
        >
          <div>
            <div
              className="text-xs uppercase font-bold tracking-wider"
              style={{ color: theme.primary }}
            >
              Doctor&apos;s Prescription?
            </div>
            <h2 className="text-2xl md:text-3xl font-extrabold mt-2">
              Upload once. We handle the rest.
            </h2>
            <p className="text-sm text-muted-foreground mt-2 max-w-md">
                A pharmacist will review your prescription and help prepare your
                order from {store.name}.
            </p>
            <Button
              size="lg"
              className="rounded-full mt-4 text-white font-semibold"
              style={{ background: theme.primary, color: theme.onPrimary }}
            >
              <Upload className="w-4 h-4 mr-2" /> Upload Prescription
            </Button>
          </div>
          <div
            className="border-2 border-dashed rounded-2xl p-8 text-center bg-background"
            style={{ borderColor: theme.primary }}
          >
            <Upload
              className="w-10 h-10 mx-auto mb-2"
              style={{ color: theme.primary }}
            />
            <div className="font-semibold">Drag & drop your prescription</div>
            <div className="text-xs text-muted-foreground mt-1">
              JPG, PNG or PDF · Max 5MB
            </div>
          </div>
        </div>
      </section>
      )}
    </>
  );
}


interface ProductSectionProps extends ProductHandlers {
  id?: string;
  title: string;
  subtitle?: string;
  items: NormalizedProduct[];
}

export function ProductSection({ id, title, subtitle, items, ...props }: ProductSectionProps) {
  if (!items.length) return null;
  return (
    <section id={id} className="container mt-12">
      <SectionTitle theme={props.theme} title={title} subtitle={subtitle} />
      <ProductRow
        items={items}
        {...productProps(
          props.theme,
          props.cartQty,
          props.onOpenMedicine,
          props.onAddToCart,
          props.wishlist,
          props.onToggleWishlist,
        )}
      />
    </section>
  );
}
function productProps(
  theme: ProductHandlers["theme"],
  cartQty: ProductHandlers["cartQty"],
  onOpenMedicine: ProductHandlers["onOpenMedicine"],
  onAddToCart: ProductHandlers["onAddToCart"],
  wishlist: ProductHandlers["wishlist"],
  onToggleWishlist: ProductHandlers["onToggleWishlist"],
): ProductHandlers {
  return {
    theme,
    cartQty,
    onOpenMedicine,
    onAddToCart,
    wishlist,
    onToggleWishlist,
  };
}
function ProductRow({
  items,
  cartQty,
  onOpenMedicine,
  onAddToCart,
  wishlist,
  onToggleWishlist,
}: ProductHandlers & { items: NormalizedProduct[] }) {
  return (
    <>
      <div className="hidden md:grid md:grid-cols-4 lg:grid-cols-5 gap-3">
        {items.map((medicine) => (
          <MedicineCard
            key={medicine.id}
            medicine={medicine}
            cartQty={cartQty(medicine.id)}
            onAdd={() => onAddToCart(medicine, 1)}
            onInc={() => onAddToCart(medicine, 1)}
            onDec={() => onAddToCart(medicine, -1)}
            onClick={() => onOpenMedicine(medicine)}
            wishlisted={wishlist.includes(medicine.id)}
            onToggleWish={() => onToggleWishlist(medicine.id)}
          />
        ))}
      </div>
      <div className="md:hidden flex gap-3 overflow-x-auto no-scrollbar pb-2">
        {items.map((medicine) => (
          <MedicineCard
            key={medicine.id}
            medicine={medicine}
            cartQty={cartQty(medicine.id)}
            onAdd={() => onAddToCart(medicine, 1)}
            onInc={() => onAddToCart(medicine, 1)}
            onDec={() => onAddToCart(medicine, -1)}
            onClick={() => onOpenMedicine(medicine)}
            wishlisted={wishlist.includes(medicine.id)}
            onToggleWish={() => onToggleWishlist(medicine.id)}
          />
        ))}
      </div>
    </>
  );
}
function SectionTitle({
  title,
  subtitle,
  theme,
  small = false,
}: {
  title: string;
  subtitle?: string;
  theme: StoreTheme;
  small?: boolean;
}) {
  return (
    <div className="mb-4">
      <h2
        className={`${small ? "text-lg md:text-xl" : "text-xl md:text-2xl"} font-extrabold tracking-tight`}
        style={{ color: theme.dark || "inherit" }}
      >
        {title}
      </h2>
      {subtitle && (
        <p className="text-sm text-muted-foreground mt-0.5">{subtitle}</p>
      )}
    </div>
  );
}
