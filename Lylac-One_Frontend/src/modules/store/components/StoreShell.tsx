"use client";

import { useStoreOffers, useStorefrontFeatures } from "@/modules/offers/hooks/useOffers";
import { scrollBehavior } from "@/lib/motion";
import { createContext, useContext, useEffect, useMemo, useState } from "react";
import { usePathname, useRouter } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import { toast } from "sonner";
import { viewingStore } from "@/lib/storeContext";
import { productSegment, storePaths } from "@/lib/storeSlug";
import { usePersistedState } from "@/shared/hooks/usePersistedState";
import { readShownTheme, useColourTheme } from "@/shared/theme/useColourTheme";
import { themeById } from "@/shared/theme/themes";
import { useDocumentTheme } from "@/shared/hooks/useDocumentTheme";
import { useDebouncedValue } from "@/shared/hooks/useDebouncedValue";
import { listProducts } from "@/modules/medicine/services/medicine.service";
import { useStoreCart } from "../hooks/useStoreCart";
import { buildStoreExperience, type StoreExperience } from "../lib/storeExperience";
import { readRecentSearches, recentSearchesKey, rememberSearch } from "../lib/storeSearch";
import type { StoreWithConfiguration } from "../services/store.service";
import { StoreHeader } from "./StoreHeader";
import { StoreAccountLinks } from "./StoreAccountLinks";
import { StoreBottomBar, StoreFloatingActions, StoreSearchResults } from "./StoreOverlays";
import { StoreMiniCart } from "./StoreMiniCart";
import { categoryTree } from "../lib/categoryTree";
import { suggestedSearchTerms } from "../sections/layout";
import { listManufacturers } from "@/modules/medicine/services/medicine.service";
import { useCategories } from "@/shared/hooks/useCatalog";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { type ProductId, savedIds } from "@/modules/saved/lib/savedItems";
import { useWishlist } from "@/modules/saved/hooks/useAccountLists";
import { useSavedStores } from "@/modules/saved/hooks/useSavedStores";
import { useAnalyticsSwitch } from "@/modules/analytics/useAnalyticsSwitch";
import { useT } from "@/i18n/LanguageProvider";

// How many matches the header search shows before "See all" (plan module 4.5).
export const HEADER_SEARCH_COUNT = 15;

type StoreShellValue = StoreExperience & {
  theme: StoreExperience["brand"]["theme"];
  cart: ReturnType<typeof useStoreCart>;
  wishlist: ProductId[];
  toggleWishlist: (id: ProductId) => void;
  openMedicine: (medicine: { id: string | number; slug?: string | null }) => void;
  openCategory: (category: { id: string | number }) => void;
  goToSection: (id: string) => void;
  /** This pharmacy is on the shopper's list of saved pharmacies. */
  saved: boolean;
  toggleSave: () => void;
};

// In dark mode the page, its text and its boxes follow the `.dark` colours of globals.css, as the
// cards do; the store's own light background and dark text would not be readable among them.
const DARK_SURFACES = {
  background: "hsl(var(--background))",
  text: "hsl(var(--foreground))",
  panel: "hsl(var(--accent))",
};

const StoreShellContext = createContext<StoreShellValue | null>(null);

export function useStoreShell(): StoreShellValue {
  const value = useContext(StoreShellContext);
  if (!value) throw new Error("useStoreShell is used outside a store page");
  return value;
}

// Every page under /[storeSlug] sits inside this shell (plan module 4.2): the store's
// theme, header, search, cart button and WhatsApp link stay the same on each page.
export function StoreShell({ store: input, children }: { store: StoreWithConfiguration; children: React.ReactNode }) {
  const t = useT();
  const router = useRouter();
  const pathname = usePathname();
  const experience = useMemo(() => buildStoreExperience(input, t), [input, t]);
  const { store, brand } = experience;
  const dark = useDocumentTheme() === "dark";
  const theme = useMemo(() => (dark ? { ...brand.theme, ...DARK_SURFACES } : brand.theme), [dark, brand.theme]);
  const home = storePaths.home(store.slug);

  // Calls made from here on (sign-in, search, cart) go to this store (plan module 2.4).
  useEffect(() => {
    viewingStore.set(store.code);
  }, [store.code]);

  const [darkChoice, setDarkTheme] = useColourTheme();
  const darkTheme = darkChoice !== "system" && themeById(darkChoice).dark ? "dark" : "light";
  // Saved items keep this store with each product (plan module 7.2).
  // Stored lists are read with readRefs, which accepts the older plain-id form too.
  // On the account when signed in, on this device otherwise (ADR 0042).
  const wishlistApi = useWishlist();
  const wishlistRefs = wishlistApi.refs;
  const wishlist = savedIds(wishlistRefs);
  const savedStores = useSavedStores();
  const [query, setQuery] = useState("");
  // This store's recent searches, kept on this device only (customer frontend Phase 1, 1.1).
  const [savedRecent, setRecent] = usePersistedState<unknown>(recentSearchesKey(store.code), []);
  const recentSearches = readRecentSearches(savedRecent);
  const remember = (term: string) => setRecent((current: unknown) => rememberSearch(current, term));
  const searchFor = (term: string) => {
    const q = term.trim();
    if (!q) return;
    remember(q);
    setQuery("");
    router.push(storePaths.search(store.slug, q));
  };
  // The shell stays mounted between the store's pages, and the results cover the page, so a
  // new address (cart, logo, Back) closes the search.
  const [queryPath, setQueryPath] = useState(pathname);
  if (queryPath !== pathname) {
    setQueryPath(pathname);
    setQuery("");
  }
  const { isAuthed } = useAuth();
  // The mini-cart (storefront plan §8.7): a sheet on wide screens; phones use the cart page.
  const [miniCart, setMiniCart] = useState(false);
  const wide = () => typeof window !== "undefined" && typeof window.matchMedia === "function"
    && window.matchMedia("(min-width: 1024px)").matches;
  const cart = useStoreCart(store, {
    onFirstAdd: () => {
      if (wide()) setMiniCart(true);
    },
    addedAction: { label: t("Go to cart"), onClick: () => router.push(storePaths.cart(store.slug)) },
  });
  const categoriesQuery = useCategories(store.code);
  // The search box's categories and brands are matched on the device as the shopper types (§8.5).
  const brandsQuery = useQuery({
    queryKey: ["store-brands", store.code],
    queryFn: () => listManufacturers(store.code),
    staleTime: 10 * 60_000,
  });
  const searchExtras = {
    popular: suggestedSearchTerms(store.content?.homepageSections || [], new Date(), isAuthed),
    categories: (categoriesQuery.data || [])
      .filter((category) => category.name)
      .map((category) => ({ name: String(category.name), href: storePaths.category(store.slug, category.id) })),
    brands: (brandsQuery.data || [])
      .filter((brand) => brand.id != null && brand.name)
      .map((brand) => ({
        name: String(brand.name),
        href: `${storePaths.search(store.slug)}?brand=${encodeURIComponent(String(brand.id))}`,
      })),
    onOpen: (href: string) => {
      setQuery("");
      router.push(href);
    },
  };
  const menuCategories = categoryTree(categoriesQuery.data || []).map((category) => ({
    id: category.id,
    name: category.name,
    children: category.children.map((child) => ({ id: child.id, name: child.name })),
  }));
  const saved = savedStores.has(store.code);

  // Server search within this store (plan module 4.5), so it finds products beyond the
  // first page that the home page loads.
  const term = useDebouncedValue(query.trim(), 300);
  const search = useQuery({
    queryKey: ["store-search", store.code, term, HEADER_SEARCH_COUNT],
    queryFn: () => listProducts({ store: store.code, name: term, count: HEADER_SEARCH_COUNT }),
    enabled: term.length > 0,
    staleTime: 60_000,
  });

  const toggleWishlist = (id: ProductId) => wishlistApi.toggle({ id, storeCode: store.code });
  const toggleSave = () => savedStores.toggle({ code: store.code, name: store.name, slug: store.slug });
  // the store's live offer codes (storefront plan R3); none while offers are switched off
  const liveOffers = useStoreOffers(store.code).offers.length;
  // Lylac-One's health library (storefront plan R5): in the menu only while articles are switched on
  const articlesOn = useStorefrontFeatures().articles;
  // counters for the pharmacy's activity page follow the analytics switch (storefront plan R6)
  useAnalyticsSwitch();
  const goToSection = (id: string) => {
    setQuery("");
    if (id === "articles" && articlesOn) {
      router.push(storePaths.articles(store.slug));
      return;
    }
    if (id === "offers" && liveOffers > 0) {
      router.push(storePaths.offers(store.slug));
      return;
    }
    const target = pathname === home ? document.getElementById(id) : null;
    if (target) target.scrollIntoView({ behavior: scrollBehavior(), block: "start" });
    else router.push(storePaths.section(store.slug, id));
  };
  const openMedicine = (medicine: { id: string | number; slug?: string | null }) => {
    // Opening a product from the header results counts as a search for the typed text.
    if (query.trim()) remember(query);
    setQuery("");
    router.push(storePaths.product(store.slug, productSegment(medicine)));
  };
  const openCategory = (category: { id: string | number }) =>
    router.push(storePaths.category(store.slug, category.id));
  const openCart = () => {
    setQuery("");
    if (wide()) setMiniCart(true);
    else router.push(storePaths.cart(store.slug));
  };
  // the mini-cart closes when the shopper moves to another page
  const [cartPath, setCartPath] = useState(pathname);
  if (cartPath !== pathname) {
    setCartPath(pathname);
    if (miniCart) setMiniCart(false);
  }
  const path = pathname || "";
  // the bar would cover the cart's, checkout's and product page's own buttons
  const showBottomBar = !/\/(cart|checkout)$/.test(path) && !/\/product\//.test(path);
  const bottomCurrent = path === home ? "home" : /\/(categories|category)(\/|$)/.test(path) ? "categories" : null;

  const value: StoreShellValue = {
    ...experience,
    theme,
    cart,
    wishlist,
    toggleWishlist,
    openMedicine,
    openCategory,
    goToSection,
    saved,
    toggleSave,
  };
  const themeStyle = {
    "--pf-primary": theme.primary,
    "--pf-secondary": theme.secondary,
    "--pf-accent": theme.accent,
    "--pf-dark": theme.dark,
    "--pf-hero": theme.hero,
    "--pf-surface": theme.background,
    "--pf-radius": theme.borderRadius,
    "--radius": theme.borderRadius,
    fontFamily: theme.font,
  } as React.CSSProperties;
  const searching = query.trim().length > 0;
  const notify = () => toast.success(t("We will notify you when it is available"));

  return (
    <StoreShellContext.Provider value={value}>
      <div
        style={{ ...themeStyle, backgroundColor: theme.background, color: theme.text }}
        className="storefront-theme min-h-screen bg-background"
        data-header-style={theme.headerStyle || undefined}
        data-footer-style={theme.footerStyle || undefined}
        data-card-style={theme.cardStyle || undefined}
        data-button-style={theme.buttonStyle || undefined}
      >
        <StoreHeader
          store={store}
          brand={brand}
          theme={theme}
          query={query}
          onQueryChange={setQuery}
          onSubmitSearch={searchFor}
          recentSearches={recentSearches}
          cartCount={cart.cartCount}
          saved={saved}
          onToggleSave={toggleSave}
          darkTheme={darkTheme}
          onToggleTheme={() => setDarkTheme(themeById(readShownTheme()).dark ? "light" : "midnight")}
          onOpenCart={openCart}
          onMarketplace={() => router.push("/")}
          onScroll={goToSection}
          navigation={store.content?.navigation}
          hasOffers={(store.content?.offers ?? []).length > 0 || liveOffers > 0}
          hasArticles={articlesOn}
          categories={menuCategories}
          wishlistCount={wishlist.length}
          searchExtras={searchExtras}
          account={<StoreAccountLinks theme={theme} />}
        />
        {searching && (
          <StoreSearchResults
            query={query.trim()}
            results={search.data?.products || []}
            total={search.data?.total ?? 0}
            loading={term !== query.trim() || search.isFetching}
            failed={search.isError}
            onRetry={() => search.refetch()}
            store={store}
            theme={theme}
            cartQty={cart.cartQty}
            onAddToCart={cart.addToCart}
            onOpenMedicine={openMedicine}
            wishlist={wishlist}
            onToggleWishlist={toggleWishlist}
            onClear={() => setQuery("")}
            onSeeAll={() => searchFor(query)}
            onSearchAll={() => router.push("/?view=search")}
            onNotify={notify}
          />
        )}
        {!searching && children}
        <StoreFloatingActions store={store} brand={brand} theme={theme} showBottomBar={showBottomBar} />
        {showBottomBar && (
          <StoreBottomBar store={store} theme={theme} cartCount={cart.cartCount} signedIn={isAuthed} current={bottomCurrent} />
        )}
        <StoreMiniCart
          open={miniCart}
          onOpenChange={setMiniCart}
          storeSlug={store.slug}
          theme={theme}
          freeDelivery={
            typeof experience.details.freeDeliveryAbove === "number"
              ? { storeCode: store.code, above: experience.details.freeDeliveryAbove }
              : undefined
          }
        />
      </div>
    </StoreShellContext.Provider>
  );
}
