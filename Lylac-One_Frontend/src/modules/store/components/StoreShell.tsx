"use client";

import { scrollBehavior } from "@/lib/motion";
import { createContext, useContext, useEffect, useMemo, useState } from "react";
import { usePathname, useRouter } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import { toast } from "sonner";
import { viewingStore } from "@/lib/storeContext";
import { productSegment, storePaths } from "@/lib/storeSlug";
import { useDarkMode, usePersistedState } from "@/shared/hooks/usePersistedState";
import { useDebouncedValue } from "@/shared/hooks/useDebouncedValue";
import { listProducts } from "@/modules/medicine/services/medicine.service";
import { useStoreCart } from "../hooks/useStoreCart";
import { buildStoreExperience, type StoreExperience } from "../lib/storeExperience";
import { readRecentSearches, recentSearchesKey, rememberSearch } from "../lib/storeSearch";
import type { StoreWithConfiguration } from "../services/store.service";
import { StoreHeader } from "./StoreHeader";
import { StoreAccountLinks } from "./StoreAccountLinks";
import { StoreFloatingActions, StoreSearchResults } from "./StoreOverlays";
import {
  hasProduct,
  type ProductId,
  readRefs,
  savedIds,
  toggleProduct,
  WISHLIST_KEY,
} from "@/modules/saved/lib/savedItems";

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
  const router = useRouter();
  const pathname = usePathname();
  const experience = useMemo(() => buildStoreExperience(input), [input]);
  const { store, brand } = experience;
  const theme = brand.theme;
  const home = storePaths.home(store.slug);

  // Calls made from here on (sign-in, search, cart) go to this store (plan module 2.4).
  useEffect(() => {
    viewingStore.set(store.code);
  }, [store.code]);

  const [darkTheme, setDarkTheme] = useDarkMode();
  // Saved items keep this store with each product (plan module 7.2).
  // Stored lists are read with readRefs, which accepts the older plain-id form too.
  const [savedWishlist, setWishlist] = usePersistedState<unknown>(WISHLIST_KEY, []);
  const wishlistRefs = readRefs(savedWishlist);
  const wishlist = savedIds(wishlistRefs);
  const [savedStores, setSavedStores] = usePersistedState<string[]>("lylac-saved-stores", []);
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
  const cart = useStoreCart(store);
  const saved = savedStores.includes(store.id);

  // Server search within this store (plan module 4.5), so it finds products beyond the
  // first page that the home page loads.
  const term = useDebouncedValue(query.trim(), 300);
  const search = useQuery({
    queryKey: ["store-search", store.code, term, HEADER_SEARCH_COUNT],
    queryFn: () => listProducts({ store: store.code, name: term, count: HEADER_SEARCH_COUNT }),
    enabled: term.length > 0,
    staleTime: 60_000,
  });

  const toggleWishlist = (id: ProductId) => {
    const exists = hasProduct(wishlistRefs, id);
    setWishlist((current: unknown) => toggleProduct(readRefs(current), { id, storeCode: store.code }));
    toast.success(exists ? "Removed from wishlist" : "Added to wishlist");
  };
  const toggleSave = () => {
    setSavedStores((current) =>
      current.includes(store.id) ? current.filter((id) => id !== store.id) : [...current, store.id],
    );
    toast.success(saved ? "Removed from saved pharmacies" : "Saved to your pharmacies");
  };
  const goToSection = (id: string) => {
    setQuery("");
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
    router.push(storePaths.cart(store.slug));
  };

  const value: StoreShellValue = {
    ...experience,
    theme,
    cart,
    wishlist,
    toggleWishlist,
    openMedicine,
    openCategory,
    goToSection,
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
  const notify = () => toast.success("We will notify you when it is available");

  return (
    <StoreShellContext.Provider value={value}>
      <div
        style={{ ...themeStyle, backgroundColor: theme.background, color: theme.dark }}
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
          onToggleTheme={() => setDarkTheme(darkTheme === "dark" ? "light" : "dark")}
          onOpenCart={openCart}
          onMarketplace={() => router.push("/")}
          onScroll={goToSection}
          navigation={store.content?.navigation}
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
        <StoreFloatingActions
          store={store}
          brand={brand}
          theme={theme}
          cartCount={cart.cartCount}
          onOpenCart={openCart}
          showCartBar={!/\/(cart|checkout)$/.test(pathname || "")}
        />
      </div>
    </StoreShellContext.Provider>
  );
}
