"use client";
import { useState, useCallback, useEffect, Suspense } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { AnimatePresence, motion } from "framer-motion";
import { toast } from "sonner";
import { Navbar, BottomNav, Footer } from "@/modules/store/components/AppShell";
import { HomeView } from "@/modules/marketplace/components/HomeView";
import { SearchView } from "@/modules/search/components/SearchView";
import { MedicineDetailView } from "@/modules/medicine/components/MedicineDetailView";
import {
  CartView,
  CheckoutView,
  OrdersView,
  OrderTrackingView,
  ProfileView,
  CategoriesView,
  LocationView,
  AllPharmaciesView,
} from "@/modules/cart/components/Views";
import { AuthView } from "@/modules/auth/components/AuthView";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { SettingsView } from "@/modules/customer/components/SettingsView";
import {
  ProfileSubView,
  CompareView,
  RecentlyViewedView,
} from "@/modules/customer/components/ProfileSubViews";
import { usePersistedState, useDarkMode } from "@/hooks/usePersistedState";
import { PHARMACIES } from "@/lib/constants/mockData";
import { orderApi } from "@/services";
import { cart as cartEngine, useCart } from "@/modules/cart/hooks/useCart";
import { cartCount as cartItemCount, cartViewItems, errorMessage } from "@/modules/cart/lib/cartEngine";
import { viewingStore } from "@/lib/storeContext";
import { STORE_CODE } from "@/lib/api";
import { LOCATION_STORAGE_KEY, isPickedLocation } from "@/modules/marketplace/location";
import { storePaths } from "@/lib/storeSlug";

function InnerApp() {
  const router = useRouter();
  const searchParams = useSearchParams();

  const [view, setView] = useState("home");
  const [prev, setPrev] = useState([]);
  // The area or device position used for nearby pharmacies (plan module 2.8). Nothing is
  // assumed until the customer picks one; an old saved text value is ignored.
  const [storedLocation, setLocation] = usePersistedState(LOCATION_STORAGE_KEY, null);
  const location = isPickedLocation(storedLocation) ? storedLocation : null;
  const [selectedMedicine, setSelectedMedicine] = useState(null);
  // Store code of the pharmacy page the user came from (?from=<slug>), so the
  // medicine view loads that store's catalog instead of the env default.
  const [fromStoreCode, setFromStoreCode] = useState<string | undefined>();
  const [selectedOrder, setSelectedOrder] = useState(null);
  const [profileSubRoute, setProfileSubRoute] = useState(null);

  // The one backend cart (plan module 5.1), shared with the store pages.
  const cartState = useCart();
  const cart = cartViewItems(cartState);
  const [wishlist, setWishlist] = usePersistedState("lylac-wishlist", []);
  const [compare, setCompare] = usePersistedState("lylac-compare", []);
  const [recentlyViewed, setRecentlyViewed] = usePersistedState(
    "lylac-recent",
    [],
  );
  const { isAuthed } = useAuth();
  const [theme, setTheme] = useDarkMode();

  // Read initial view from URL search params (e.g. /?view=cart&id=X)
  useEffect(() => {
    const v = searchParams.get("view");
    const id = searchParams.get("id");
    const from = searchParams.get("from");
    setFromStoreCode(from ? from.toUpperCase() : undefined);
    if (v) {
      if (id) {
        if (v === "medicine") setSelectedMedicine(id);
        if (v === "tracking") setSelectedOrder(id);
        if (v === "profile-sub") setProfileSubRoute(id);
      }
      setView(v);
    }
  }, [searchParams]);

  const navigate = useCallback(
    (v: string, param?: string) => {
      // Pharmacies -> real Next.js route
      if (v === "store") {
        // Support: mock id, mock slug, live store slug (e.g. 'default')
        const store = PHARMACIES.find(
          (p) => p.id === param || p.slug === param,
        );
        const slug = store?.slug || String(param || "").toLowerCase();
        // Stores open at /<web address name> (plan module 4.1).
        router.push(storePaths.home(slug));
        return;
      }
      if (v === "profile-sub") {
        setProfileSubRoute(param);
      }
      if (v === "medicine") {
        setSelectedMedicine(param);
        // In-app navigation comes from marketplace views, not a store page.
        setFromStoreCode(undefined);
      }
      if (v === "tracking") setSelectedOrder(param);
      setPrev((p) => [...p, view]);
      setView(v);
      if (typeof window !== "undefined")
        window.scrollTo({ top: 0, behavior: "smooth" });
    },
    [view, router],
  );

  const back = useCallback(() => {
    setPrev((p) => {
      if (p.length === 0) {
        setView("home");
        return [];
      }
      const last = p[p.length - 1];
      setView(last);
      return p.slice(0, -1);
    });
    if (typeof window !== "undefined")
      window.scrollTo({ top: 0, behavior: "smooth" });
  }, []);

  const openMedicine = (id) => {
    setRecentlyViewed((r) => [id, ...r.filter((x) => x !== id)].slice(0, 20));
    navigate("medicine", id);
  };
  const openStore = (idOrSlug) => navigate("store", idOrSlug);
  const openOrder = (id) => navigate("tracking", id);

  // Marketplace products come from the store the tab last viewed, else the configured
  // store (lib/storeContext.ts), so they go into that store's cart.
  const addToCart = (medicine, delta) => {
    if (!medicine?.isLive || !medicine?.sku) {
      toast.error("This item cannot be ordered online yet.");
      return;
    }
    const code = medicine.storeCode || fromStoreCode || viewingStore.get() || STORE_CODE;
    const store =
      cartState.store?.code === code
        ? cartState.store
        : { code, name: medicine.storeName || null, slug: null };
    const before = cartEngine.quantityOf(medicine.id, code);
    const send = () =>
      cartEngine
        .add(medicine, store, delta)
        .then(() => {
          if (delta > 0 && before === 0) toast.success(`${medicine.name} added to cart`);
        })
        .catch((error) => toast.error(errorMessage(error, "Could not update your cart")));
    if (delta > 0 && cartEngine.belongsToOtherStore(code)) {
      toast(`Your cart has items from ${cartState.store?.name || "another pharmacy"}.`, {
        description: "A cart holds one pharmacy's items.",
        action: {
          label: "Start a new cart",
          onClick: () => {
            cartEngine.reset();
            send();
          },
        },
      });
      return;
    }
    send();
  };
  const removeFromCart = (id) => {
    cartEngine
      .remove({ id })
      .then(() => toast.info("Removed from cart"))
      .catch((error) => toast.error(errorMessage(error, "Could not remove the item")));
  };
  const placeOrder = async (payload = {}) => {
    const code = cartEngine.getState().code;
    if (!code)
      throw { message: "Your cart is not connected to the pharmacy API." };
    const confirmation = await orderApi.checkoutCart({
      code,
      authed: isAuthed,
      payload,
    });
    const order = confirmation;
    cartEngine.reset();
    setView("tracking");
    setSelectedOrder(order?.id);
    return order;
  };

  const toggleWishlist = (id) => {
    setWishlist((w) => {
      const has = w.includes(id);
      toast.success(has ? "Removed from wishlist" : "Added to wishlist ❤️");
      return has ? w.filter((x) => x !== id) : [...w, id];
    });
  };
  const removeFromWishlist = (id) => {
    setWishlist((w) => w.filter((x) => x !== id));
    toast.info("Removed");
  };
  const addToCompare = (id) => {
    setCompare((c) => {
      if (c.includes(id)) {
        toast.info("Already in compare");
        return c;
      }
      if (c.length >= 4) {
        toast.error("Max 4 items to compare");
        return c;
      }
      toast.success("Added to compare");
      return [...c, id];
    });
  };
  const removeCompare = (id) => setCompare((c) => c.filter((x) => x !== id));

  const cartCount = cartItemCount(cartState);

  const commonProps = {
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
        return <SearchView {...commonProps} />;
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
        return <AllPharmaciesView onBack={back} onOpenStore={openStore} />;
      case "cart":
        return (
          <CartView
            cart={cart}
            onAddToCart={addToCart}
            onRemove={removeFromCart}
            onNavigate={navigate}
            onBack={back}
          />
        );
      case "checkout":
        return (
          <CheckoutView
            cart={cart}
            onBack={back}
            onNavigate={navigate}
            onPlaceOrder={placeOrder}
          />
        );
      case "orders":
        return <OrdersView onBack={back} onOpenOrder={openOrder} />;
      case "tracking":
        return <OrderTrackingView orderId={selectedOrder} onBack={back} />;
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
            wishlist={wishlist}
            addToCart={addToCart}
            cart={cart}
            removeFromWishlist={removeFromWishlist}
          />
        );
      case "compare":
        return (
          <CompareView
            onBack={back}
            compareIds={compare}
            removeCompare={removeCompare}
            addToCart={addToCart}
            cart={cart}
          />
        );
      case "recently-viewed":
        return (
          <RecentlyViewedView
            onBack={back}
            recentIds={recentlyViewed}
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
            wishlist={wishlist}
            addToCart={addToCart}
            cart={cart}
            removeFromWishlist={removeFromWishlist}
          />
        );
      case "auth":
        return (
          <AuthView
            onBack={back}
            onSuccess={back}
          />
        );
      case "upload":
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
      {!hideNav && (
        <Navbar
          location={location?.label ?? "Choose location"}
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

const App = () => (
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

export default App;
