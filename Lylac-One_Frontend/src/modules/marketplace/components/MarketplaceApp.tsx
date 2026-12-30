"use client";
import { useState, useCallback, useEffect, Suspense } from "react";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { AnimatePresence, motion } from "framer-motion";
import { toast } from "sonner";
import { Navbar, BottomNav, Footer } from "@/modules/store/components/AppShell";
import { SiteStrip } from "@/modules/brand/components/SiteStrip";
import { HomeView } from "@/modules/marketplace/components/HomeView";
import { RecentShopsView } from "@/modules/shop-history/components/RecentShopsView";
import { SearchView } from "@/modules/search/components/SearchView";
import { parseSearchState, searchHref } from "@/modules/search/lib/searchQuery";
import { parsePharmacyListQuery, pharmacyListHref } from "@/modules/marketplace/lib/pharmacyListQuery";
import { MedicineDetailView } from "@/modules/medicine/components/MedicineDetailView";
import { OrdersView } from "@/modules/order/components/OrdersView";
import { ordersHref, parseOrderFilters } from "@/modules/order/lib/orderFilters";
import { OrderTrackingView } from "@/modules/order/components/OrderTrackingView";
import { ProfileView } from "@/modules/customer/components/ProfileView";
import { CategoriesView } from "@/modules/marketplace/components/CategoriesView";
import { LocationView } from "@/modules/marketplace/components/LocationView";
import { AllPharmaciesView } from "@/modules/marketplace/components/AllPharmaciesView";
import { AuthView } from "@/modules/auth/components/AuthView";
import { safeReturnPath } from "@/lib/returnPath";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { SettingsView } from "@/modules/customer/components/SettingsView";
import { ProfileSubView, UnavailableScreen } from "@/modules/customer/components/ProfileSubViews";
import { CompareView, RecentlyViewedView } from "@/modules/saved/components/SavedItemsViews";
import { useWishlist } from "@/modules/saved/hooks/useAccountLists";
import { usePersistedState, useDarkMode } from "@/hooks/usePersistedState";
import { PHARMACIES } from "@/lib/constants/mockData";
import { CartRedirect } from "@/modules/cart/components/CartRedirect";
import { cart as cartEngine, useCart } from "@/modules/cart/hooks/useCart";
import { cartCount as cartItemCount, cartViewItems, errorMessage } from "@/modules/cart/lib/cartEngine";
import { viewingStore } from "@/lib/storeContext";
import { STORE_CODE } from "@/lib/api";
import { LOCATION_STORAGE_KEY, isPickedLocation } from "@/modules/marketplace/location";
import { storePaths } from "@/lib/storeSlug";
import { isScreenAvailable } from "@/lib/previewScreens";
import { appViewUrl, screenFromAddress, type Navigate } from "@/lib/appNav";
import type { AddToCart, SavedProductInput, ScreenProps } from "@/modules/marketplace/screenProps";
import { scrollBehavior } from "@/lib/motion";
import {
  addRecent,
  addToCompareList,
  COMPARE_KEY,
  COMPARE_MAX,
  readRefs,
  RECENT_KEY,
  removeProduct,
  type ProductId,
  savedIds,
  toRef,
} from "@/modules/saved/lib/savedItems";
import { useT } from "@/i18n/LanguageProvider";

// How many screens this tab has opened inside the app, so Back never leaves the site. Kept outside
// the component: /, /categories and /account each draw the app anew.
let inAppSteps = 0;

function InnerApp() {
  const t = useT();
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();

  // Read the address for the first render too: starting on "home" would mount the home screen,
  // and ask for the store's data, on the sign-in and other screens.
  const [opened] = useState(() => screenFromAddress(pathname, searchParams));
  const [view, setView] = useState(opened.view);
  // The area or device position used for nearby pharmacies (plan module 2.8). Nothing is
  // assumed until the customer picks one; an old saved text value is ignored.
  const [storedLocation, setLocation] = usePersistedState<unknown>(LOCATION_STORAGE_KEY, null);
  const location = isPickedLocation(storedLocation) ? storedLocation : null;
  const [selectedMedicine, setSelectedMedicine] = useState<string | null>(null);
  // Store code of the pharmacy page the user came from (?from=<slug>), so the
  // medicine view loads that store's catalog instead of the env default.
  const [fromStoreCode, setFromStoreCode] = useState<string | undefined>();
  const [selectedOrder, setSelectedOrder] = useState<string | null>(opened.view === "tracking" ? opened.id : null);
  // The store an order was placed at, so its detail loads from that store (plan module 5.4).
  const [selectedOrderStore, setSelectedOrderStore] = useState<string | null>(opened.store);
  const [profileSubRoute, setProfileSubRoute] = useState<string | null>(opened.view === "profile-sub" ? opened.id : null);

  // The one backend cart (plan module 5.1), shared with the store pages.
  const cartState = useCart();
  const cart = cartViewItems(cartState);
  // Saved items are references to real products, with the store they came from (plan module 7.2).
  // The wishlist is on the account when signed in, on this device otherwise (ADR 0042).
  const wishlistApi = useWishlist();
  const [savedCompare, setCompare] = usePersistedState<unknown>(COMPARE_KEY, []);
  const [savedRecent, setRecentlyViewed] = usePersistedState<unknown>(RECENT_KEY, []);
  const wishlistRefs = wishlistApi.refs;
  const compareRefs = readRefs(savedCompare);
  const recentRefs = readRefs(savedRecent);
  const wishlist = savedIds(wishlistRefs);
  const compare = savedIds(compareRefs);
  const { isAuthed } = useAuth();
  const [theme, setTheme] = useDarkMode();

  // The address decides the screen (plan module 7.3): /?view=<screen>&id=<item>, / is home, and the
  // categories and the account have addresses of their own (brand site plan, 6.4 and 6.5).
  useEffect(() => {
    const { view: v, id, store, from } = screenFromAddress(pathname, searchParams);
    setFromStoreCode(from ? from.toUpperCase() : undefined);
    if (id) {
      if (v === "medicine") setSelectedMedicine(id);
      if (v === "tracking") {
        setSelectedOrder(id);
        setSelectedOrderStore(store);
      }
      if (v === "profile-sub") setProfileSubRoute(id);
    }
    setView(v);
  }, [pathname, searchParams]);

  const navigate = useCallback<Navigate>(
    (v, param, extras) => {
      // Pharmacies -> real Next.js route
      if (v === "store") {
        // Support: mock id, mock slug, live store slug (e.g. 'default')
        const store = PHARMACIES.find(
          (p) => p.id === String(param) || p.slug === String(param),
        );
        const slug = store?.slug || String(param || "").toLowerCase();
        // Stores open at /<web address name> (plan module 4.1).
        router.push(storePaths.home(slug));
        return;
      }
      inAppSteps += 1;
      router.push(appViewUrl(v, param, extras));
      if (typeof window !== "undefined")
        window.scrollTo({ top: 0, behavior: scrollBehavior() });
    },
    [router],
  );

  const back = useCallback(() => {
    if (inAppSteps > 0) {
      inAppSteps -= 1;
      router.back();
    } else {
      // Opened straight from a link: go to the marketplace home, not off the site.
      router.replace("/");
    }
    if (typeof window !== "undefined")
      window.scrollTo({ top: 0, behavior: scrollBehavior() });
  }, [router]);

  // The store a product shown here belongs to: the pharmacy page the visitor came from, else
  // the store the tab last viewed, else the configured store.
  const currentStore = () => fromStoreCode || viewingStore.get() || STORE_CODE || null;
  // A product of another pharmacy (saved, recent) must be read from that pharmacy.
  const openMedicine = (id: ProductId, storeCode?: string | null) => {
    const ref = toRef(id, storeCode || currentStore());
    if (ref) setRecentlyViewed((r: unknown) => addRecent(readRefs(r), ref));
    navigate("medicine", id, storeCode ? { from: storeCode } : undefined);
  };
  const openStore = (idOrSlug: string) => navigate("store", idOrSlug);
  const openOrder = (id: number | string, storeCode?: string | null) =>
    navigate("tracking", String(id), { store: storeCode || null });

  // Marketplace products come from the store the tab last viewed, else the configured
  // store (lib/storeContext.ts), so they go into that store's cart.
  const addToCart: AddToCart = (medicine, delta) => {
    if (!medicine?.isLive || !medicine?.sku) {
      toast.error(t("This item cannot be ordered online yet."));
      return;
    }
    const code = medicine.storeCode || fromStoreCode || viewingStore.get() || STORE_CODE;
    const store = cartEngine.cartFor(code)?.store || { code, name: medicine.storeName || null, slug: null, currency: null };
    const before = cartEngine.quantityOf(medicine.id, code);
    // Each pharmacy keeps its own cart, side by side (plan module 6.2), so nothing is replaced.
    cartEngine
      .add(medicine, store, delta)
      .then(() => {
        if (delta > 0 && before === 0) toast.success(t("{name} added to cart", { name: medicine.name }));
      })
      .catch((error) => toast.error(t(errorMessage(error, t("Could not update your cart")))));
  };
  const toggleWishlist = (product: SavedProductInput) => {
    const ref = toRef(product, currentStore());
    if (!ref) return;
    wishlistApi.toggle(ref);
  };
  const removeFromWishlist = (id: ProductId) => {
    wishlistApi.remove(id);
    toast.info(t("Removed"));
  };
  const addToCompare = (product: SavedProductInput) => {
    const ref = toRef(product, currentStore());
    if (!ref) return;
    const { outcome } = addToCompareList(compareRefs, ref);
    if (outcome === "already") toast.info(t("Already in compare"));
    else if (outcome === "full") toast.error(t("You can compare up to {COMPARE_MAX} items", { COMPARE_MAX }));
    else {
      setCompare((c: unknown) => addToCompareList(readRefs(c), ref).refs);
      toast.success(t("Added to compare"));
    }
  };
  const removeCompare = (id: ProductId) => setCompare((c: unknown) => removeProduct(readRefs(c), id));

  const cartCount = cartItemCount(cartState);

  const commonProps: ScreenProps = {
    cart,
    onAddToCart: addToCart,
    onNavigate: navigate,
    onBack: back,
    onOpenMedicine: openMedicine,
    onOpenStore: openStore,
    wishlist,
    toggleWishlist,
  };

  const renderView = () => {
    switch (view) {
      case "home":
        return <HomeView {...commonProps} location={location} />;
      case "search":
        return (
          <SearchView
            {...commonProps}
            initial={parseSearchState((key) => searchParams.get(key))}
            onStateChange={(state) => {
              const href = searchHref(state);
              if (href !== `/?${searchParams.toString()}`) router.replace(href, { scroll: false });
            }}
          />
        );
      case "medicine":
        return (
          <MedicineDetailView
            medicineId={selectedMedicine}
            storeCode={fromStoreCode}
            {...commonProps}
            addToCompare={addToCompare}
            compare={compare}
          />
        );
      case "all-pharmacies":
        return (
          <AllPharmaciesView
            location={location}
            onBack={back}
            onOpenStore={openStore}
            onPickLocation={() => navigate("location")}
            initial={parsePharmacyListQuery((key) => searchParams.get(key))}
            onQueryChange={(query) => {
              const href = pharmacyListHref(query);
              if (href !== `/?${searchParams.toString()}`) router.replace(href, { scroll: false });
            }}
          />
        );
      case "cart":
        return <CartRedirect to="cart" />;
      case "checkout":
        return <CartRedirect to="checkout" />;
      case "orders":
        return (
          <OrdersView
            onBack={back}
            onOpenOrder={openOrder}
            filters={parseOrderFilters((key) => searchParams.get(key))}
            onFiltersChange={(filters) => router.replace(ordersHref(filters))}
          />
        );
      case "tracking":
        return (
          <OrderTrackingView
            orderId={selectedOrder}
            storeCode={selectedOrderStore}
            onBack={back}
          />
        );
      case "profile":
        return <ProfileView onBack={back} onNavigate={navigate} />;
      case "categories":
        return <CategoriesView onBack={back} onNavigate={navigate} />;
      case "location":
        return (
          <LocationView
            onBack={back}
            currentLocation={location}
            onSelect={(l) => {
              setLocation(l);
              back();
            }}
          />
        );
      case "settings":
        return (
          <SettingsView
            onBack={back}
            theme={theme}
            setTheme={setTheme}
            onNavigate={navigate}
          />
        );
      case "wishlist":
        return (
          <ProfileSubView
            view="wishlist"
            onBack={back}
            onNavigate={navigate}
            wishlist={wishlistRefs}
            addToCart={addToCart}
            cart={cart}
            removeFromWishlist={removeFromWishlist}
          />
        );
      case "compare":
        return (
          <CompareView
            onBack={back}
            compareRefs={compareRefs}
            removeCompare={removeCompare}
            addToCart={addToCart}
            cart={cart}
          />
        );
      case "recent-shops":
        return (
          <RecentShopsView
            onBack={back}
            onOpenStore={openStore}
            addressPage={Math.max(1, Number.parseInt(searchParams.get("page") || "1", 10) || 1)}
            onPageChange={(next) => router.push(next > 1 ? `/?view=recent-shops&page=${next}` : "/?view=recent-shops", { scroll: false })}
          />
        );
      case "recently-viewed":
        return (
          <RecentlyViewedView
            onBack={back}
            recentRefs={recentRefs}
            addToCart={addToCart}
            cart={cart}
            onOpenMedicine={openMedicine}
          />
        );
      case "profile-sub":
        return (
          <ProfileSubView
            view={profileSubRoute}
            onBack={back}
            onNavigate={navigate}
            wishlist={wishlistRefs}
            addToCart={addToCart}
            cart={cart}
            removeFromWishlist={removeFromWishlist}
          />
        );
      case "auth":
        return (
          <AuthView
            mode={searchParams.get("mode") === "signup" ? "signup" : "login"}
            onBack={() => {
              // Sign-in opened from a store page goes back there, not to the marketplace.
              const next = safeReturnPath(searchParams.get("next"));
              if (next) router.replace(next);
              else back();
            }}
            onSuccess={() => {
              // Sign-in opened from a store page or checkout goes back there.
              const next = safeReturnPath(new URLSearchParams(window.location.search).get("next"));
              if (next) router.replace(next);
              else back();
            }}
          />
        );
      case "upload":
        // Prescription upload has no backend yet (plan module 7.1).
        if (!isScreenAvailable("upload")) {
          return <UnavailableScreen onBack={back} onSettings={() => navigate("settings")} />;
        }
        return (
          <div className="container py-12 text-center max-w-lg mx-auto">
            <div className="w-20 h-20 mx-auto rounded-full bg-accent flex items-center justify-center mb-4 text-3xl">
              📄
            </div>
            <h2 className="text-2xl font-bold">Upload Prescription</h2>
            <p className="text-muted-foreground mt-2">
              Our pharmacist will verify and prepare your order.
            </p>
            <div className="mt-6 border-2 border-dashed border-primary rounded-2xl p-10 bg-accent/30 cursor-pointer hover:bg-accent transition">
              <div className="text-5xl mb-2">📤</div>
              <div className="font-semibold">Tap to upload</div>
              <div className="text-xs text-muted-foreground mt-1">
                JPG, PNG, PDF (max 5MB)
              </div>
            </div>
            <button
              onClick={back}
              className="mt-6 text-sm text-primary font-semibold"
            >
              Back to Home
            </button>
          </div>
        );
      default:
        return <HomeView {...commonProps} location={location} />;
    }
  };

  const hideNav = view === "auth";

  return (
    <div className="min-h-screen flex flex-col bg-background">
      {!hideNav && <SiteStrip menus />}
      {!hideNav && (
        <Navbar
          location={location ? t(location.label) : t("Choose location")}
          cartCount={cartCount}
          onNavigate={navigate}
          currentView={view}
          theme={theme}
          onToggleTheme={() => setTheme(theme === "dark" ? "light" : "dark")}
          onLoginClick={() => navigate("auth")}
          isAuthed={isAuthed}
        />
      )}
      <main className="flex-1 animate-fade-in">
        <AnimatePresence mode="wait">
          <motion.div
            key={view + (profileSubRoute || "") + (selectedMedicine || "")}
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0 }}
            transition={{ duration: 0.22 }}
          >
            {renderView()}
          </motion.div>
        </AnimatePresence>
      </main>
      {!hideNav && <Footer />}
      {!hideNav && (
        <BottomNav
          currentView={view}
          onNavigate={navigate}
          cartCount={cartCount}
        />
      )}
    </div>
  );
}

/** Lylac-One's shopping and account screens; the address decides which one shows. */
export const MarketplaceApp = () => (
  <Suspense
    fallback={
      <div className="min-h-screen flex items-center justify-center">
        <div className="w-8 h-8 border-2 border-primary border-t-transparent rounded-full animate-spin" />
      </div>
    }
  >
    <InnerApp />
  </Suspense>
);
