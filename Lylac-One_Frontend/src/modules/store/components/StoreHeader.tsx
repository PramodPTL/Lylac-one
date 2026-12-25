"use client";

import Link from "next/link";
import { useState } from "react";
import { storePaths } from "@/lib/storeSlug";
import { isScreenAvailable } from "@/lib/previewScreens";
import {
  ChevronLeft,
  Heart,
  Menu,
  Moon,
  Phone,
  ShoppingCart,
  Sun,
  Clock,
} from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Sheet, SheetContent, SheetTrigger } from "@/components/ui/sheet";
import { StoreImage } from "./StoreImage";
import { StoreSearchBox } from "./StoreSearchBox";
import type { ConfigRecord, StoreBrand, StoreInfo, StoreTheme } from "../lib/storeExperience";

export const STORE_NAV_ITEMS = [
  { id: "home", label: "Home" },
  { id: "medicines", label: "Medicines" },
  { id: "categories", label: "Categories" },
  { id: "offers", label: "Offers" },
  { id: "about", label: "About Us" },
  { id: "contact", label: "Contact Us" },
];

// The default menu lists only what the store page really has (storefront plan R0, P13): there is
// no "Health Products" section, and "Offers" appears only when the store shows an offer.
export function defaultStoreNavItems({ hasOffers }: { hasOffers: boolean }) {
  return STORE_NAV_ITEMS.filter((item) => item.id !== "offers" || hasOffers);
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
}: StoreHeaderProps) {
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
    : defaultStoreNavItems({ hasOffers });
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
              {store.acceptingOrders === false
                ? "Not accepting orders"
                : "Accepting orders"}
            </span>
          </div>
          <button
            onClick={onMarketplace}
            className="flex items-center gap-1 opacity-80 hover:opacity-100 transition"
          >
            <ChevronLeft className="w-3 h-3" /> Back to Marketplace
          </button>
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
                alt={`${store.name} logo`}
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
              <div className="text-[10px] text-muted-foreground truncate leading-tight italic">
                {brand.slogan}
              </div>
            </div>
          </Link>

          <div className="flex-1 hidden md:block max-w-lg mx-4">
            <StoreSearchBox
              storeCode={store.code}
              idPrefix="store-search"
              label={`Search medicines at ${store.name}`}
              placeholder={`Search medicines at ${store.name.split(" ")[0]}...`}
              query={query}
              onQueryChange={onQueryChange}
              onSearch={(term) => onSubmitSearch?.(term)}
              recent={recentSearches}
              primary={theme.primary}
            />
          </div>

          <div className="ml-auto flex items-center gap-1 shrink-0">
            <button
              onClick={onToggleSave}
              className="hidden sm:flex p-2 rounded-full hover:bg-muted"
              aria-label="Save pharmacy"
            >
              <Heart
                className={`w-5 h-5 ${saved ? "fill-rose-500 text-rose-500" : ""}`}
              />
            </button>
            <button
              onClick={onToggleTheme}
              className="p-2 rounded-full hover:bg-muted"
              aria-label="Toggle theme"
            >
              {darkTheme === "dark" ? (
                <Sun className="w-5 h-5" />
              ) : (
                <Moon className="w-5 h-5" />
              )}
            </button>
            <button
              onClick={onOpenCart}
              className="relative p-2 rounded-full hover:bg-muted"
              aria-label="Open cart"
            >
              <ShoppingCart className="w-5 h-5" />
              {cartCount > 0 && (
                <Badge
                  className="absolute -top-0.5 -right-0.5 h-5 w-5 flex items-center justify-center p-0 text-[10px] text-white border-0"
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
                  className="md:hidden p-2 rounded-full hover:bg-muted"
                  aria-label="Open store menu"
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
                  {visibleNavItems.map((item) => (
                    <button
                      key={item.id}
                      onClick={() => navigateTo(item.id)}
                      className="block w-full text-left py-3 border-b border-border font-medium hover:text-primary"
                    >
                      {item.label}
                    </button>
                  ))}
                  <button
                    onClick={onMarketplace}
                    className="block w-full text-left py-3 mt-4 text-xs text-muted-foreground"
                  >
                    Back to Marketplace
                  </button>
                </div>
              </SheetContent>
            </Sheet>
          </div>
        </div>

        <nav className="hidden md:block border-t border-border">
          <div className="container flex items-center gap-1 h-11 overflow-x-auto no-scrollbar">
            {visibleNavItems.map((item) => (
              <button
                key={item.id}
                onClick={() => onScroll(item.id)}
                className="px-3 py-1.5 rounded-full text-sm font-semibold transition whitespace-nowrap hover:bg-muted"
              >
                {item.label}
              </button>
            ))}
          </div>
        </nav>
        <div className="md:hidden container pb-3">
          <StoreSearchBox
            storeCode={store.code}
            idPrefix="store-search-phone"
            label={`Search medicines at ${store.name}`}
            placeholder="Search medicines..."
            query={query}
            onQueryChange={onQueryChange}
            onSearch={(term) => onSubmitSearch?.(term)}
            recent={recentSearches}
            primary={theme.primary}
          />
        </div>
      </header>
    </>
  );
}
