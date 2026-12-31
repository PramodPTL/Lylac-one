"use client";

// Home page sections moved here from StoreCatalogSections.tsx unchanged (storefront plan R1a):
// each one is drawn by the section renderer. Their markup and behaviour are as before.

import { StoreImage } from "@/modules/store/components/StoreImage";
import { useState } from "react";
import { motion } from "framer-motion";
import { Award, ChevronRight, ShieldCheck, Star, Truck, Upload, Pill } from "lucide-react";
import { NamedIcon } from "@/shared/components/NamedIcon";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { StoreState } from "@/modules/store/components/StoreState";
import { parseSectionSettings } from "../lib/storeExperience";
import { isScreenAvailable } from "@/lib/previewScreens";
import type { ConfigRecord } from "../lib/storeExperience";
import { ProductSection, SectionTitle } from "./common";
import type { HomeContext } from "./context";
import { assetUrl, linkTarget, parseTypedLink, type LinkTarget } from "../lib/typedLink";
import { useT } from "@/i18n/LanguageProvider";

/** Follows a typed link: a call or WhatsApp opens outside, anything else moves within the store. */
function go(target: LinkTarget) {
  if (target.external) window.open(target.href, "_blank", "noopener,noreferrer");
  else window.location.assign(target.href);
}

export function HeroSection({ ctx }: { ctx: HomeContext }) {
  const t = useT();
  const { store, brand, details, theme, onScroll } = ctx;
  // A picture that cannot be loaded is treated as no picture, so the layout closes up.
  const [failedImage, setFailedImage] = useState<string | null>(null);
  const homepageSections: ConfigRecord[] = store.content?.homepageSections || [];
  const heroSection = homepageSections.find(
    (section) => section.sectionType?.toUpperCase() === "HERO",
  );
  const heroConfiguration = parseSectionSettings(heroSection?.configuration);
  const heroImage = brand.heroImage === failedImage ? null : brand.heroImage;
  // A typed link chosen in the new editor; without one the button scrolls to the products as before.
  const heroTarget = linkTarget(parseTypedLink(heroConfiguration.link), store, { phone: brand.contact, whatsapp: brand.whatsapp });
  return (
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
              ? t("{yearsInBusiness} years of trust", { yearsInBusiness: brand.yearsInBusiness })
              : brand.established
                ? t("Serving since {established}", { established: brand.established })
                : t("Your neighborhood pharmacy")}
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
                onClick={() => (heroTarget ? go(heroTarget) : onScroll("medicines"))}
                className="rounded-full h-12 px-6 font-bold bg-white text-black hover:bg-white/95"
                style={{ color: theme.brandPrimary ?? theme.primary }}
              >
                {heroConfiguration.ctaText || t("Shop Medicines")}{" "}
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
                <Upload className="w-4 h-4 mr-2" /> {" "}{t("Upload Prescription")}
              </Button>
            )}
          </div>
          <div className="mt-6 flex flex-wrap gap-x-6 gap-y-2 text-sm">
            <span className="flex items-center gap-1.5">
              <ShieldCheck className="w-4 h-4" />{" "}{t(brand.licenseNo ? "Licensed Pharmacy" : "Local Pharmacy")}
            </span>
            <span className="flex items-center gap-1.5">
              <Truck className="w-4 h-4" /> {" "}{t("Delivery {avgDelivery}", { avgDelivery: details.avgDelivery })}
            </span>
            {typeof store.rating === "number" && typeof store.reviews === "number" && (
              <span className="flex items-center gap-1.5">
                <Star className="w-4 h-4" /> {" "}{t("{rating} ★ ({value} reviews)", { rating: store.rating, value: store.reviews.toLocaleString() })}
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

  );
}

export function LegacyOffersSection({ ctx }: { ctx: HomeContext }) {
  const t = useT();
  const { store, theme } = ctx;
  const visibleOffers = ctx.offers;
  return (
    <>
      {visibleOffers.length > 0 && (
        <section id="offers" className="container mt-10">
        <SectionTitle
          theme={theme}
          title={t("Featured Offers")}
          subtitle={t("Exclusive at {name}", { name: store.name })}
        />
        <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {visibleOffers.map((offer) => (
            <Card
              key={offer.title}
              className="p-5 text-white"
              style={{ background: offer.color || theme.primary }}
            >
              <div className="text-xs uppercase font-bold opacity-90">
                {t("Store Offer")}
              </div>
              <div className="text-xl font-extrabold mt-1">{offer.title}</div>
              <div className="text-sm opacity-90 mt-1">{offer.subtitle}</div>
            </Card>
          ))}
        </div>
        </section>
      )}
    </>
  );
}

export function BannerSection({ ctx, section }: { ctx: HomeContext; section: ConfigRecord }) {
  const { store, theme, onScroll, brand } = ctx;
  // A typed link chosen in the new editor (P12); today's banners keep scrolling to the contact card.
  const bannerTarget = linkTarget(parseTypedLink(parseSectionSettings(section.configuration).link), store,
    { phone: brand.contact, whatsapp: brand.whatsapp });
  return (
    <section
      className="container mt-10"
    >
      <div
        className="overflow-hidden grid md:grid-cols-2 items-center"
        style={{
          background: theme.panel,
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
              onClick={() => (bannerTarget ? go(bannerTarget) : onScroll("contact"))}
            >
              {parseSectionSettings(section.configuration).ctaText}
            </Button>
          )}
        </div>
        {section.imageUrl && (
          <img
            src={assetUrl(section.imageUrl) ?? section.imageUrl}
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
  );
}

export function CategoriesSection({ ctx }: { ctx: HomeContext }) {
  const t = useT();
  const { store, theme, onScroll, onOpenCategory } = ctx;
  const visibleCategories = ctx.categories;
  return (
    <>
      {visibleCategories.length > 0 && (
      <section id="categories" className="container mt-12">
        <SectionTitle
          theme={theme}
          title={t("Shop by Category")}
          subtitle={t("Curated for {name} customers", { name: store.name })}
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
    </>
  );
}

export function FeaturedProductsSection({ ctx }: { ctx: HomeContext }) {
  const t = useT();
  const { store, theme, cartQty, onOpenMedicine, onAddToCart, wishlist, onToggleWishlist } = ctx;
  const featuredProducts = ctx.featuredProducts;
  return (
    <ProductSection
      title={t("Featured products")}
      subtitle={t("Picked by {name}", { name: store.name })}
      items={featuredProducts}
      theme={theme}
      cartQty={cartQty}
      onOpenMedicine={onOpenMedicine}
      onAddToCart={onAddToCart}
      wishlist={wishlist}
      onToggleWishlist={onToggleWishlist}
    />
  );
}

export function CatalogueSection({ ctx }: { ctx: HomeContext }) {
  const t = useT();
  const {
    store,
    theme,
    cartQty,
    onOpenMedicine,
    onAddToCart,
    wishlist,
    onToggleWishlist,
    productsState,
    onRetryProducts,
    catalogueCovered,
    categoryRows: children,
  } = ctx;
  // Real data only (plan module 4.6): sections show what the store's catalogue holds and
  // nothing else, so there are no sample categories, offers or made-up product groups.
  const featured = ctx.products.slice(0, 10);
  return (
    <>
      {/* The category rows below already hold the whole list, so they take its place (and its
          address, for the "Medicines" links). */}
      {catalogueCovered ? (
        <div id="medicines">{children}</div>
      ) : (
        <>
          {productsState !== "ready" || featured.length === 0 ? (
        <section id="medicines" className="container mt-12">
          <SectionTitle theme={theme} title={t("Shop at {name}", { name: store.name })} subtitle={undefined} />
          <StoreState
            kind={productsState === "ready" ? "empty" : productsState === "error" ? "error" : "loading"}
            theme={theme}
            title={
              productsState === "error"
                ? t("We could not load this pharmacy's products.")
                : productsState === "loading"
                  ? t("Loading products")
                  : t("{name} has no products listed yet.", { name: store.name })
            }
            onRetry={onRetryProducts}
          />
        </section>
      ) : (
        <ProductSection
          id="medicines"
          title={t("Shop at {name}", { name: store.name })}
          subtitle={t("Products from this pharmacy's catalogue")}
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
          style={{ background: theme.panel }}
        >
          <div>
            <div
              className="text-xs uppercase font-bold tracking-wider"
              style={{ color: theme.primary }}
            >
              {t("Doctor's Prescription?")}
            </div>
            <h2 className="text-2xl md:text-3xl font-extrabold mt-2">
              {t("Upload once. We handle the rest.")}
            </h2>
            <p className="text-sm text-muted-foreground mt-2 max-w-md">
                {t("A pharmacist will review your prescription and help prepare your order from {name}.", { name: store.name })}
            </p>
            <Button
              size="lg"
              className="rounded-full mt-4 text-white font-semibold"
              style={{ background: theme.primary, color: theme.onPrimary }}
            >
              <Upload className="w-4 h-4 mr-2" /> {" "}{t("Upload Prescription")}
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
            <div className="font-semibold">{t("Drag & drop your prescription")}</div>
            <div className="text-xs text-muted-foreground mt-1">
              {t("JPG, PNG or PDF · Max 5MB")}
            </div>
          </div>
        </div>
      </section>
      )}
    </>
  );
}
