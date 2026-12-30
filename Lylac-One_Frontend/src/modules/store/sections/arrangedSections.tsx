"use client";

// Section types for stores that arranged their home page in the new editor (storefront plan R1b,
// §7.2). Each one checks "hidden when" before drawing anything, its heading included.

import { track } from "@/modules/analytics/lib/events";
import { sectionTarget } from "@/modules/analytics/components/SeenTracker";
import Link from "next/link";
import { useState, type ReactNode } from "react";
import { useQuery } from "@tanstack/react-query";
import { ChevronDown, MessageCircle, Package, Phone, Pill, RotateCcw, Tag, LayoutGrid } from "lucide-react";
import { storePaths } from "@/lib/storeSlug";
import { listBestSellers, listFeatured, listProducts, type NormalizedProduct } from "@/modules/medicine/services/medicine.service";
import { listManufacturers } from "@/modules/medicine/services/medicine.service";
import { ImageCarousel, type CarouselSlide } from "@/shared/components/ImageCarousel";
import { ProductCarousel } from "@/shared/components/ProductCarousel";
import { NamedIcon } from "@/shared/components/NamedIcon";
import { StoreImage } from "@/modules/store/components/StoreImage";
import { BuyAgainRow } from "@/modules/store/components/BuyAgainRow";
import { RecentlyViewed } from "@/modules/store/components/StoreHomeSections";
import { assetUrl, linkTarget, parseTypedLink, whatsappHref } from "../lib/typedLink";
import { idList, isLive, numberSetting, stringSetting, type SectionSettings } from "./settings";
import { SectionTitle } from "./common";
import type { HomeContext } from "./context";
import type { PlacedSection } from "./layout";
import { useT } from "@/i18n/LanguageProvider";
import { msg } from "@/i18n/translate";

type Props = { ctx: HomeContext; section: PlacedSection };

function Heading({ ctx, section, fallback, children }: Props & { fallback: string; children?: ReactNode }) {
  return (
    <div className="flex items-baseline justify-between gap-3">
      <SectionTitle theme={ctx.theme} title={section.record?.title || fallback} subtitle={section.record?.subtitle} />
      {children}
    </div>
  );
}

/** A button or link that follows a typed link; nothing when the link leads nowhere usable. */
function TypedLinkButton({ ctx, settings, label, onClick }: { ctx: HomeContext; settings: SectionSettings; label?: string; onClick?: () => void }) {
  const target = linkTarget(parseTypedLink(settings.link), ctx.store, { phone: ctx.brand.contact, whatsapp: ctx.brand.whatsapp });
  if (!target || !label) return null;
  const style = { background: ctx.theme.primary, color: ctx.theme.onPrimary };
  const className = "mt-4 inline-flex h-11 items-center rounded-full px-5 font-semibold";
  return target.external ? (
    <a href={target.href} target="_blank" rel="noopener noreferrer" className={className} style={style} onClick={onClick}>
      {label}
    </a>
  ) : (
    <Link href={target.href} className={className} style={style} onClick={onClick}>
      {label}
    </Link>
  );
}

export function BannerCarouselSection({ ctx, section }: Props) {
  const t = useT();
  const now = new Date();
  const raw = Array.isArray(section.settings.slides) ? section.settings.slides : [];
  const slides: CarouselSlide[] = raw
    .filter((slide): slide is SectionSettings => Boolean(slide) && typeof slide === "object")
    .filter((slide) => isLive(slide, now))
    .flatMap((slide, index) => {
      const title = stringSetting(slide, "title", 255);
      const text = stringSetting(slide, "text", 500);
      const wide = assetUrl(stringSetting(slide, "image", 500));
      const phone = assetUrl(stringSetting(slide, "mobileImage", 500)) || wide;
      const alt = stringSetting(slide, "alt", 255) || title || "";
      // a slide with neither picture nor title is skipped
      if (!wide && !title) return [];
      return [{
        key: `${index}-${title ?? wide}`,
        name: title || alt || t("Slide {number}", { number: index + 1 }),
        content: (
          <div className="relative overflow-hidden" style={{ borderRadius: ctx.theme.borderRadius, background: ctx.theme.accent }}>
            {wide && (
              <picture>
                {phone && <source media="(max-width: 767px)" srcSet={phone} />}
                <img
                  src={wide}
                  alt={alt}
                  loading={index === 0 ? "eager" : "lazy"}
                  className="w-full aspect-square md:aspect-[8/3] object-cover"
                />
              </picture>
            )}
            {(title || text) && (
              <div className={wide ? "absolute inset-x-0 bottom-0 bg-gradient-to-t from-black/70 to-transparent p-5 md:p-8 text-white" : "p-6 md:p-10"}>
                {title && <h3 className="text-xl md:text-3xl font-extrabold">{title}</h3>}
                {text && <p className="mt-1 text-sm md:text-base max-w-xl">{text}</p>}
                <TypedLinkButton ctx={ctx} settings={slide} label={stringSetting(slide, "ctaText", 40)}
                  onClick={() => track(ctx.store.code, "BANNER_CLICK", `${sectionTarget(section)}:${raw.indexOf(slide)}`)} />
              </div>
            )}
          </div>
        ),
      }];
    });
  if (!slides.length) return null;
  return (
    <section className="container mt-8">
      <ImageCarousel
        label={section.record?.title || t("{name} offers and news", { name: ctx.store.name })}
        slides={slides}
        autoplay={section.settings.autoplay !== false}
        accent={ctx.theme.primary}
      />
    </section>
  );
}

const QUICK_ACTIONS: Record<string, { label: string; icon: typeof Phone }> = {
  WHATSAPP: { label: msg("WhatsApp us"), icon: MessageCircle },
  CALL: { label: msg("Call the pharmacy"), icon: Phone },
  BUY_AGAIN: { label: msg("Buy again"), icon: RotateCcw },
  CATEGORIES: { label: msg("All categories"), icon: LayoutGrid },
  OFFERS: { label: msg("Offers"), icon: Tag },
  ORDERS: { label: msg("My orders"), icon: Package },
};

export function QuickActionsSection({ ctx, section }: Props) {
  const t = useT();
  const wanted = Array.isArray(section.settings.actions) ? section.settings.actions.filter((a): a is string => typeof a === "string") : [];
  const actions = wanted.flatMap((action) => {
    const meta = QUICK_ACTIONS[action];
    if (!meta) return [];
    if (action === "WHATSAPP") return ctx.brand.whatsapp ? [{ action, ...meta, href: whatsappHref(ctx.brand.whatsapp, ctx.store.name), external: true }] : [];
    if (action === "CALL") return ctx.brand.contact ? [{ action, ...meta, href: `tel:${ctx.brand.contact.replace(/[^\d+]/g, "")}`, external: true }] : [];
    if (action === "BUY_AGAIN") return ctx.signedIn ? [{ action, ...meta, href: storePaths.section(ctx.store.slug, "buy-again"), external: false }] : [];
    if (action === "CATEGORIES") return [{ action, ...meta, href: storePaths.categories(ctx.store.slug), external: false }];
    if (action === "OFFERS") {
      if (ctx.liveOffers) return [{ action, ...meta, href: storePaths.offers(ctx.store.slug), external: false }];
      return ctx.offers.length ? [{ action, ...meta, href: storePaths.section(ctx.store.slug, "offers"), external: false }] : [];
    }
    if (action === "ORDERS") return ctx.signedIn ? [{ action, ...meta, href: "/account/orders", external: false }] : [];
    return [];
  });
  if (!actions.length) return null;
  return (
    <nav aria-label={section.record?.title || t("Quick actions")} className="container mt-6">
      <ul className="flex gap-3 overflow-x-auto no-scrollbar md:flex-wrap">
        {actions.map(({ action, label, icon: Icon, href, external }) => (
          <li key={action} className="shrink-0">
            <a
              href={href}
              {...(external ? { target: "_blank", rel: "noopener noreferrer" } : {})}
              className="flex min-h-11 items-center gap-2 rounded-full border px-4 py-2 text-sm font-semibold"
              style={{ borderColor: ctx.theme.primary, color: ctx.theme.primary }}
            >
              <Icon className="w-4 h-4" aria-hidden /> {t(label)}
            </a>
          </li>
        ))}
      </ul>
    </nav>
  );
}

function CategoryTile({ ctx, category }: { ctx: HomeContext; category: HomeContext["categories"][number] }) {
  const picture = assetUrl(category.image);
  return (
    <Link href={storePaths.category(ctx.store.slug, category.id)} className="flex flex-col items-center gap-2 group min-w-0">
      <span
        className="w-16 h-16 md:w-20 md:h-20 rounded-2xl flex items-center justify-center overflow-hidden"
        style={{ background: ctx.theme.accent, color: ctx.theme.primary }}
      >
        {picture ? (
          <StoreImage
            src={picture}
            alt=""
            className="w-full h-full object-contain"
            fallback={<NamedIcon name={category.icon} fallback={Pill} className="w-7 h-7" />}
          />
        ) : category.icon ? (
          <NamedIcon name={category.icon} fallback={Pill} className="w-7 h-7" />
        ) : (
          <span className="text-2xl font-extrabold" aria-hidden>
            {(category.name || "?").charAt(0).toUpperCase()}
          </span>
        )}
      </span>
      <span className="text-sm font-medium text-center leading-tight line-clamp-2">{category.name}</span>
    </Link>
  );
}

function chosenCategories(ctx: HomeContext, settings: SectionSettings, max: number) {
  const ids = idList(settings, "categoryIds", max);
  // a deleted or hidden category in settings is dropped when drawn
  return ids.length
    ? ids.flatMap((id) => ctx.categories.filter((category) => category.id === id))
    : ctx.categories;
}

export function CategoryGridSection({ ctx, section }: Props) {
  const t = useT();
  const limit = numberSetting(section.settings, "limit", 8, 1, 24);
  const categories = chosenCategories(ctx, section.settings, 50).slice(0, limit);
  if (!categories.length) return null;
  return (
    <section className="container mt-10" aria-label={section.record?.title || t("Shop by category")}>
      <Heading ctx={ctx} section={section} fallback={t("Shop by category")}>
        <Link href={storePaths.categories(ctx.store.slug)} className="text-sm font-semibold whitespace-nowrap" style={{ color: ctx.theme.primary }}>
          {t("View all")}<span className="sr-only"> {t("categories")}</span>
        </Link>
      </Heading>
      <div className="grid grid-rows-2 grid-flow-col auto-cols-[22%] gap-4 overflow-x-auto no-scrollbar md:grid-rows-none md:grid-flow-row md:grid-cols-6 lg:grid-cols-8">
        {categories.map((category) => (
          <CategoryTile key={category.id} ctx={ctx} category={category} />
        ))}
      </div>
    </section>
  );
}

export function HealthConcernsSection({ ctx, section }: Props) {
  const t = useT();
  const categories = chosenCategories(ctx, section.settings, 16).filter((category) =>
    idList(section.settings, "categoryIds", 16).includes(category.id));
  if (!categories.length) return null;
  return (
    <section className="container mt-10" aria-label={section.record?.title || t("Shop by health concern")}>
      <Heading ctx={ctx} section={section} fallback={t("Shop by health concern")} />
      <div className="flex gap-4 overflow-x-auto no-scrollbar md:grid md:grid-cols-6 lg:grid-cols-8">
        {categories.map((category) => (
          <div key={category.id} className="shrink-0 w-24 md:w-auto">
            <CategoryTile ctx={ctx} category={category} />
          </div>
        ))}
      </div>
    </section>
  );
}

/** The products a row shows, from its source. Guarded sources ask for promotable products only. */
function rowQuery(ctx: HomeContext, settings: SectionSettings, limit: number) {
  const store = ctx.store.code;
  const source = settings.source;
  switch (source) {
    case "FEATURED":
      return { key: ["row", store, "FEATURED"], fn: () => listFeatured(store) };
    case "GROUP": {
      const group = stringSetting(settings, "groupCode", 50) || "FEATURED_ITEM";
      return { key: ["row", store, "GROUP", group], fn: () => listFeatured(store, group) };
    }
    case "BEST_SELLERS":
      return { key: ["row", store, "BEST_SELLERS", limit], fn: () => listBestSellers(store, limit) };
    case "BRAND": {
      const brand = settings.brandId;
      return typeof brand === "number"
        ? { key: ["row", store, "BRAND", brand], fn: async () => (await listProducts({ store, manufacturer: String(brand), count: 24, promotable: true })).products }
        : null;
    }
    case "NEWEST":
      return { key: ["row", store, "NEWEST", limit], fn: async () => (await listProducts({ store, sort: "newest", count: limit })).products };
    case "CATEGORY": {
      const category = settings.categoryId;
      return typeof category === "number"
        ? { key: ["row", store, "CATEGORY", category, limit], fn: async () => (await listProducts({ store, category: String(category), count: limit })).products }
        : null;
    }
    default:
      return null;
  }
}

const ROW_TITLES: Record<string, string> = {
  FEATURED: msg("Featured products"),
  GROUP: msg("Picked for you"),
  BEST_SELLERS: msg("Popular at this pharmacy"),
  BRAND: msg("From this brand"),
  NEWEST: msg("New arrivals"),
  CATEGORY: msg("Products"),
};

export function ProductRowSection({ ctx, section, first }: Props & { first?: boolean }) {
  const t = useT();
  const limit = numberSetting(section.settings, "limit", 10, 4, 12);
  const query = rowQuery(ctx, section.settings, limit);
  const result = useQuery({
    queryKey: query?.key ?? ["row", "none"],
    queryFn: query?.fn ?? (async () => [] as NormalizedProduct[]),
    enabled: Boolean(query),
    staleTime: 60_000,
  });
  if (!query) return null;
  const title = section.record?.title || t(ROW_TITLES[String(section.settings.source)] || "Products");
  if (result.isError) {
    // only the first product row offers a retry; others disappear
    return first ? (
      <section className="container mt-10">
        <SectionTitle theme={ctx.theme} title={title} />
        <p className="text-sm text-muted-foreground">
          {t("Could not load.")}{" "}
          <button type="button" className="underline font-semibold min-h-11" onClick={() => result.refetch()}>
            {t("Retry")}
          </button>
        </p>
      </section>
    ) : null;
  }
  if (result.isLoading) {
    // a placeholder of the final height, so the page does not jump
    return <section className="container mt-10" aria-hidden><div className="h-72" /></section>;
  }
  const items = (result.data || []).slice(0, limit);
  if (items.length < 2) return null;
  return (
    <section className="container mt-10" aria-label={title}>
      <SectionTitle theme={ctx.theme} title={title} subtitle={section.record?.subtitle} />
      <ProductCarousel items={items} label={title} />
    </section>
  );
}

export function BrandsSection({ ctx, section }: Props) {
  const t = useT();
  const brands = useQuery({
    queryKey: ["store-brands", ctx.store.code],
    queryFn: () => listManufacturers(ctx.store.code),
    staleTime: 60_000,
  });
  const chosen = idList(section.settings, "brandIds", 50);
  const limit = numberSetting(section.settings, "limit", 12, 1, 24);
  const list = (brands.data || [])
    .filter((brand) => brand.code !== "DEFAULT" && typeof brand.id === "number")
    .filter((brand) => !chosen.length || chosen.includes(brand.id as number))
    .slice(0, limit);
  if (!list.length) return null;
  return (
    <section className="container mt-10" aria-label={section.record?.title || t("Brands")}>
      <Heading ctx={ctx} section={section} fallback={t("Brands")} />
      <ul className="flex gap-3 overflow-x-auto no-scrollbar md:grid md:grid-cols-6">
        {list.map((brand) => {
          const logo = assetUrl(brand.image);
          return (
            <li key={brand.id} className="shrink-0 w-32 md:w-auto">
              <Link
                href={`${storePaths.search(ctx.store.slug)}?brand=${brand.id}`}
                className="flex h-20 items-center justify-center rounded-2xl border border-border bg-background p-3 text-center text-sm font-semibold"
              >
                {logo ? (
                  <StoreImage src={logo} alt={brand.name || ""} className="max-h-full max-w-full object-contain" fallback={<span>{brand.name}</span>} />
                ) : (
                  <span>{brand.name}</span>
                )}
              </Link>
            </li>
          );
        })}
      </ul>
    </section>
  );
}

export function OfferCardSection({ ctx, section }: Props) {
  const t = useT();
  const title = section.record?.title;
  if (!title) return null;
  return (
    <section className="container mt-8" aria-label={title}>
      <div className="p-5 rounded-2xl" style={{ background: ctx.theme.primary, color: ctx.theme.onPrimary }}>
        <div className="text-xs uppercase font-bold opacity-90">{t("Store offer")}</div>
        <div className="text-xl font-extrabold mt-1">{title}</div>
        {section.record?.subtitle && <div className="text-sm opacity-90 mt-1">{section.record.subtitle}</div>}
      </div>
    </section>
  );
}

export function FaqSection({ ctx, section }: Props) {
  const t = useT();
  const raw = Array.isArray(section.settings.items) ? section.settings.items : [];
  const items = raw
    .filter((item): item is SectionSettings => Boolean(item) && typeof item === "object")
    .map((item) => ({ question: stringSetting(item, "question", 255), answer: stringSetting(item, "answer", 1000) }))
    .filter((item): item is { question: string; answer: string } => Boolean(item.question && item.answer))
    .slice(0, 20);
  const [open, setOpen] = useState<number | null>(null);
  if (!items.length) return null;
  return (
    <section className="container mt-10" aria-label={section.record?.title || t("Questions and answers")}>
      <SectionTitle theme={ctx.theme} title={section.record?.title || t("Questions and answers")} subtitle={section.record?.subtitle} />
      <ul className="divide-y divide-border rounded-2xl border border-border">
        {items.map((item, index) => {
          const id = `${section.key}-faq-${index}`;
          return (
            <li key={id}>
              <h3>
                <button
                  type="button"
                  aria-expanded={open === index}
                  aria-controls={id}
                  onClick={() => setOpen(open === index ? null : index)}
                  className="flex w-full min-h-11 items-center justify-between gap-3 px-4 py-3 text-left font-semibold"
                >
                  {item.question}
                  <ChevronDown className={`w-4 h-4 shrink-0 transition-transform ${open === index ? "rotate-180" : ""}`} aria-hidden />
                </button>
              </h3>
              <div id={id} hidden={open !== index} className="px-4 pb-4 text-sm whitespace-pre-line">
                {item.answer}
              </div>
            </li>
          );
        })}
      </ul>
    </section>
  );
}

export function BuyAgainSection({ section }: Props) {
  return <BuyAgainRow limit={numberSetting(section.settings, "limit", 8, 1, 20)} />;
}

export function RecentlyViewedSection({ section }: Props) {
  return <RecentlyViewed limit={numberSetting(section.settings, "limit", 5, 1, 20)} />;
}
