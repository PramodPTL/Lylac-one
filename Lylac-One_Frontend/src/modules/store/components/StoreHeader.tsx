"use client";

import Link from "next/link";
import { useState } from "react";
import { storePaths } from "@/lib/storeSlug";
import { isScreenAvailable } from "@/lib/previewScreens";
import {
  ChevronDown,
  ChevronLeft,
  Heart,
  Menu,
  Moon,
  Phone,
  ShoppingCart,
  Store,
  Sun,
  Clock,
} from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Sheet, SheetContent, SheetTrigger } from "@/components/ui/sheet";
import { StoreImage } from "./StoreImage";
import { StoreSearchBox, type SearchExtras } from "./StoreSearchBox";
import type { ConfigRecord, StoreBrand, StoreInfo, StoreTheme } from "../lib/storeExperience";
import { useT } from "@/i18n/LanguageProvider";
import { LanguageSelect } from "@/i18n/LanguageSelect";
import { msg } from "@/i18n/translate";

export const STORE_NAV_ITEMS = [
  { id: "home", label: msg("Home") },
  { id: "medicines", label: msg("Medicines") },
  { id: "offers", label: msg("Offers") },
  { id: "articles", label: msg("Articles") },
  { id: "about", label: msg("About Us") },
];

/** A category in the store menu, with its subcategories (storefront plan §8.2). */
export interface MenuCategory {
  id: number;
  name: string;
  children: { id: number; name: string }[];
}

/** How many categories the desktop bar shows before "All categories". */
export const MENU_CATEGORIES = 6;

// The default menu lists only what the store page really has (storefront plan R0, P13, and R2
// §8.2): no "Health Products" section; Offers and Articles only when the store has them.
export function defaultStoreNavItems({ hasOffers, hasArticles = false }: { hasOffers: boolean; hasArticles?: boolean }) {
  return STORE_NAV_ITEMS.filter(
    (item) => (item.id !== "offers" || hasOffers) && (item.id !== "articles" || hasArticles),
  );
}

interface StoreHeaderProps {
  store: StoreInfo;
  brand: StoreBrand;
  theme: StoreTheme;
  query: string;
  onQueryChange: (query: string) => void;
  /** Opens the store's search page for a term (from the box, a suggestion or a recent search). */
  onSubmitSearch?: (term: string) => void;
  /** This store's recent searches on this device, newest first. */
  recentSearches?: string[];
  cartCount: number;
  saved: boolean;
  onToggleSave: () => void;
  onToggleTheme: () => void;
  darkTheme: string;
  onOpenCart: () => void;
  onMarketplace: () => void;
  onScroll: (id: string) => void;
  /** The store's own menu from its configuration; the default menu shows when it is empty. */
  navigation?: ConfigRecord[];
  /** Log in and sign up, or the shopper's account. */
  account?: React.ReactNode;
  /** True when the home page shows at least one offer; the default menu links it only then. */
  hasOffers?: boolean;
  /** True when the store has published articles (release R5). */
  hasArticles?: boolean;
  /** The store's visible categories for the menu, top level first. */
  categories?: MenuCategory[];
  /** How many products the shopper keeps in their wishlist. */
  wishlistCount?: number;
  /** Suggested terms, categories and brands for the search box (storefront plan §8.5). */
  searchExtras?: SearchExtras;
}

export function StoreHeader({
  store,
  brand,
  theme,
  query,
  onQueryChange,
  onSubmitSearch,
  recentSearches = [],
  cartCount,
  saved,
  onToggleSave,
  onToggleTheme,
  darkTheme,
  onOpenCart,
  onMarketplace,
  onScroll,
  navigation = [],
  account,
  hasOffers = false,
  hasArticles = false,
  categories = [],
  wishlistCount = 0,
  searchExtras,
}: StoreHeaderProps) {
  const t = useT();
  const [mobileMenu, setMobileMenu] = useState(false);
  const navItems = navigation.length
    ? navigation
        .filter((item) => item.active !== false && item.label)
        .sort(
          (left, right) => (left.displayOrder || 0) - (right.displayOrder || 0),
        )
        .map((item) => ({
          id: String(item.url || item.label)
            .replace(/^#/, "")
            .replace(/^\//, "")
            .toLowerCase()
            .replace(/\s+/g, "-"),
          label: String(item.label),
          url: typeof item.url === "string" ? item.url : undefined,
        }))
    : defaultStoreNavItems({ hasOffers, hasArticles }).map((item) => ({ ...item, label: t(item.label) }));
  // The store's own menu wins; otherwise its categories sit after Home and Medicines.
  const menuCategories = navigation.length ? [] : categories.slice(0, MENU_CATEGORIES);
  const moreCategories = !navigation.length && categories.length > MENU_CATEGORIES;
  const initial = (
    <div
      className="w-11 h-11 rounded-2xl flex items-center justify-center text-white text-xl font-bold shadow-lg"
      style={{ background: theme.hero, color: theme.onHero }}
    >
      {store.logo}
    </div>
  );
  // No link to the prescription upload section while there is none (plan module 7.1).
  const visibleNavItems = navItems.filter((item) => item.id !== "rx-upload" || isScreenAvailable("upload"));

  const navigateTo = (id: string) => {
    onScroll(id);
    setMobileMenu(false);
  };

  return (
    <>
      <div className="text-white text-xs" style={{ background: theme.dark, color: theme.onDark }}>
        <div className="container flex items-center justify-between h-8">
          <div className="flex items-center gap-3">
            {brand.contact && (
              <span className="flex items-center gap-1">
                <Phone className="w-3 h-3" /> {brand.contact}
              </span>
            )}
            {store.hours && (
              <span className="hidden sm:flex items-center gap-1">
                <Clock className="w-3 h-3" /> {store.hours}
              </span>
            )}
            <span
              className="hidden sm:inline-flex items-center rounded-full px-2 py-0.5"
              style={{
                color: store.acceptingOrders === false ? "#FEE2E2" : "#DCFCE7",
                background:
                  store.acceptingOrders === false
                    ? "rgba(127, 29, 29, 0.45)"
                    : "rgba(20, 83, 45, 0.45)",
              }}
            >
              {t(store.acceptingOrders === false ? "Not accepting orders" : "Accepting orders")}
            </span>
          </div>
        </div>
      </div>

      <header className="sticky top-0 z-40 bg-background/95 backdrop-blur-sm border-b border-border shadow-xs">
        <div className="container flex items-center gap-3 h-16">
          <Link
            href={storePaths.home(store.slug)}
            className="flex items-center gap-2.5 min-w-0 flex-1 md:flex-none md:shrink-0"
          >
            {store.logoUrl ? (
              <StoreImage
                src={store.logoUrl}
                alt={t("{name} logo", { name: store.name })}
                className="w-11 h-11 rounded-2xl object-contain shadow-xs"
                fallback={initial}
              />
            ) : (
              initial
            )}
            <div className="min-w-0">
              <div
                className="font-bold text-base md:text-lg leading-tight truncate"
                style={{ color: theme.primary }}
              >
                {store.name}
              </div>
              <div className="text-xs text-muted-foreground truncate leading-tight italic">
                {brand.slogan}
              </div>
            </div>
          </Link>

          <div className="flex-1 hidden md:block max-w-lg mx-4">
            <StoreSearchBox
              storeCode={store.code}
              idPrefix="store-search"
              label={t("Search medicines at {name}", { name: store.name })}
              placeholder={t("Search medicines at {value}...", { value: store.name.split(" ")[0] })}
              query={query}
              onQueryChange={onQueryChange}
              onSearch={(term) => onSubmitSearch?.(term)}
              recent={recentSearches}
              primary={theme.primary}
              extras={searchExtras}
            />
          </div>

          <div className="ml-auto flex items-center gap-1 shrink-0">
            {/* The heart is the shopper's wishlist (P14); saving the pharmacy is in the menu. */}
            <Link
              href="/account/wishlist"
              className="relative hidden sm:flex p-2.5 rounded-full hover:bg-muted"
              aria-label={wishlistCount ? t(wishlistCount === 1 ? "Wishlist, {wishlistCount} product" : "Wishlist, {wishlistCount} products", { wishlistCount }) : t("Wishlist")}
            >
              <Heart className="w-5 h-5" />
              {wishlistCount > 0 && (
                <Badge
                  aria-hidden
                  className="absolute -top-0.5 -right-0.5 h-5 min-w-5 flex items-center justify-center px-1 text-xs border-0"
                  style={{ background: theme.secondary, color: theme.onSecondary }}
                >
                  {wishlistCount}
                </Badge>
              )}
            </Link>
            <span className="hidden sm:inline-flex">
              <LanguageSelect compact />
            </span>
            <button
              onClick={onToggleTheme}
              className="hidden sm:flex p-2.5 rounded-full hover:bg-muted"
              aria-label={t("Toggle theme")}
            >
              {darkTheme === "dark" ? (
                <Sun className="w-5 h-5" />
              ) : (
                <Moon className="w-5 h-5" />
              )}
            </button>
            <button
              onClick={onOpenCart}
              className="relative p-2.5 rounded-full hover:bg-muted"
              aria-label={cartCount ? t(cartCount === 1 ? "Open cart, {cartCount} item" : "Open cart, {cartCount} items", { cartCount }) : t("Open cart")}
            >
              <ShoppingCart className="w-5 h-5" />
              {cartCount > 0 && (
                <Badge
                  aria-hidden
                  className="absolute -top-0.5 -right-0.5 h-5 min-w-5 flex items-center justify-center px-1 text-xs text-white border-0"
                  style={{ background: theme.secondary, color: theme.onSecondary }}
                >
                  {cartCount}
                </Badge>
              )}
            </button>
            {account}
            <Sheet open={mobileMenu} onOpenChange={setMobileMenu}>
              <SheetTrigger asChild>
                <button
                  className="md:hidden p-2.5 rounded-full hover:bg-muted"
                  aria-label={t("Open store menu")}
                >
                  <Menu className="w-5 h-5" />
                </button>
              </SheetTrigger>
              <SheetContent side="right" className="w-72">
                <div className="pt-4">
                  <div
                    className="text-lg font-bold mb-4"
                    style={{ color: theme.primary }}
                  >
                    {store.name}
                  </div>
                  <nav aria-label={t("Store menu")}>
                    {visibleNavItems.map((item) => (
                      <button
                        key={item.id}
                        onClick={() => navigateTo(item.id)}
                        className="block w-full text-left py-3 border-b border-border font-medium hover:text-primary"
                      >
                        {item.label}
                      </button>
                    ))}
                    {(menuCategories.length > 0 || moreCategories) && (
                      <div className="py-3 border-b border-border">
                        <div className="text-xs font-semibold uppercase tracking-wide text-muted-foreground mb-1">{t("Categories")}</div>
                        <ul>
                          {menuCategories.map((category) => (
                            <li key={category.id}>
                              <Link
                                href={storePaths.category(store.slug, category.id)}
                                onClick={() => setMobileMenu(false)}
                                className="block py-2.5 font-medium"
                              >
                                {category.name}
                              </Link>
                            </li>
                          ))}
                          <li>
                            <Link
                              href={storePaths.categories(store.slug)}
                              onClick={() => setMobileMenu(false)}
                              className="block py-2.5 font-semibold"
                              style={{ color: theme.primary }}
                            >
                              {t("All categories")}
                            </Link>
                          </li>
                        </ul>
                      </div>
                    )}
                  </nav>
                  <button
                    type="button"
                    onClick={onToggleSave}
                    aria-pressed={saved}
                    className="flex w-full items-center gap-2 text-left py-3 border-b border-border font-medium"
                  >
                    <Store className="w-4 h-4" aria-hidden /> {" "}{t(saved ? "Saved pharmacy" : "Save pharmacy")}
                  </button>
                  <LanguageSelect className="flex w-full py-1.5 border-b border-border font-medium" />
                  <button
                    type="button"
                    onClick={onToggleTheme}
                    className="flex w-full items-center gap-2 text-left py-3 border-b border-border font-medium sm:hidden"
                  >
                    {darkTheme === "dark" ? <Sun className="w-4 h-4" aria-hidden /> : <Moon className="w-4 h-4" aria-hidden />}
                    {t(darkTheme === "dark" ? "Light theme" : "Dark theme")}
                  </button>
                  <Link
                    href="/"
                    onClick={(event) => { event.preventDefault(); setMobileMenu(false); onMarketplace(); }}
                    className="flex items-center gap-1 w-full text-left py-3 mt-4 text-sm text-muted-foreground"
                  >
                    <ChevronLeft className="w-4 h-4" aria-hidden /> {" "}{t("Back to Marketplace")}
                  </Link>
                </div>
              </SheetContent>
            </Sheet>
          </div>
        </div>

        <nav className="hidden md:block border-t border-border" aria-label={t("Store menu")}>
          <ul className="container flex flex-wrap items-center gap-1 min-h-11 py-1">
            {visibleNavItems.map((item) => (
              <li key={item.id}>
                <button
                  onClick={() => onScroll(item.id)}
                  className="px-3 py-1.5 rounded-full text-sm font-semibold transition whitespace-nowrap hover:bg-muted"
                >
                  {item.label}
                </button>
              </li>
            ))}
            {menuCategories.map((category, index) => (
              // tablets show the first three, so the bar stays one row
              <li key={category.id} className={`relative group ${index >= 3 ? "hidden lg:block" : ""}`}>
                <Link
                  href={storePaths.category(store.slug, category.id)}
                  className="inline-flex items-center gap-1 px-3 py-1.5 rounded-full text-sm font-semibold whitespace-nowrap hover:bg-muted"
                >
                  {category.name}
                  {category.children.length > 0 && <ChevronDown className="w-3.5 h-3.5" aria-hidden />}
                </Link>
                {category.children.length > 0 && (
                  // opens on hover and when a link inside has the keyboard focus
                  <ul
                    aria-label={t("Inside {name}", { name: category.name })}
                    className="absolute left-0 top-full z-50 hidden min-w-48 rounded-xl border border-border bg-background py-1 shadow-lg group-hover:block group-focus-within:block"
                  >
                    {category.children.map((child) => (
                      <li key={child.id}>
                        <Link href={storePaths.category(store.slug, child.id)} className="block px-3 py-2 text-sm hover:bg-muted">
                          {child.name}
                        </Link>
                      </li>
                    ))}
                  </ul>
                )}
              </li>
            ))}
            {(menuCategories.length > 0 || moreCategories) && (
              <li>
                <Link
                  href={storePaths.categories(store.slug)}
                  className="px-3 py-1.5 rounded-full text-sm font-semibold whitespace-nowrap hover:bg-muted"
                  style={{ color: theme.primary }}
                >
                  {t("All categories")}
                </Link>
              </li>
            )}
          </ul>
        </nav>
        <div className="md:hidden container pb-3">
          <StoreSearchBox
            storeCode={store.code}
            idPrefix="store-search-phone"
            label={t("Search medicines at {name}", { name: store.name })}
            placeholder={t("Search medicines...")}
            query={query}
            onQueryChange={onQueryChange}
            onSearch={(term) => onSubmitSearch?.(term)}
            recent={recentSearches}
            primary={theme.primary}
            extras={searchExtras}
          />
        </div>
      </header>
    </>
  );
}
