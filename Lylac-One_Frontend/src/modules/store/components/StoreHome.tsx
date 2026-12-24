"use client";

import { useRouter } from "next/navigation";
import { toast } from "sonner";
import { useQuery } from "@tanstack/react-query";
import { useCategories, useProducts } from "@/shared/hooks/useCatalog";
import { listFeatured } from "@/modules/medicine/services/medicine.service";
import { offeredMethods, paymentLabel } from "@/modules/order/lib/checkout";
import { listPaymentMethods } from "@/modules/order/services/order.service";
import { StoreCatalogSections } from "./StoreCatalogSections";
import { StoreInformationSections } from "./StoreInformationSections";
import { BuyAgainRow } from "./BuyAgainRow";
import { StoreHomeSections, useCategoryCoverage } from "./StoreHomeSections";
import { useStoreShell } from "./StoreShell";

// The store's home page inside StoreShell.
export function StoreHome() {
  const router = useRouter();
  const { store, brand, details, theme, cart, wishlist, toggleWishlist, openMedicine, openCategory, goToSection } =
    useStoreShell();
  const productsQuery = useProducts({ store: store.code, count: 24 });
  const categoriesQuery = useCategories(store.code);
  // Optional: a store without a featured group, or a failed read, simply has no such row.
  const featuredQuery = useQuery({
    queryKey: ["store-featured", store.code],
    queryFn: () => listFeatured(store.code),
    staleTime: 60_000,
  });
  // What checkout will offer, so the contact card never says something else.
  const paymentQuery = useQuery({
    queryKey: ["store-payment-methods", store.code],
    queryFn: () => listPaymentMethods(store.code),
    staleTime: 300_000,
  });
  const products = productsQuery.data?.products || [];
  const categories = categoriesQuery.data || [];
  // The home list shows the first ten; it is left out when the category rows hold them all.
  const coverage = useCategoryCoverage(store.code, categories, products.slice(0, 10));
  const productsState = productsQuery.isError
    ? "error"
    : productsQuery.isLoading || coverage.pending
      ? "loading"
      : "ready";

  return (
    <>
      <StoreCatalogSections
        store={store}
        brand={brand}
        details={details}
        theme={theme}
        products={products}
        categories={categories}
        offers={store.content?.offers}
        cartQty={cart.cartQty}
        onOpenMedicine={openMedicine}
        onAddToCart={cart.addToCart}
        wishlist={wishlist}
        onToggleWishlist={toggleWishlist}
        onScroll={goToSection}
        onOpenCategory={openCategory}
        productsState={productsState}
        onRetryProducts={() => productsQuery.refetch()}
        featuredProducts={featuredQuery.data}
        catalogueCovered={productsState === "ready" && coverage.covered}
      >
        <StoreHomeSections categories={categories} />
      </StoreCatalogSections>
      <BuyAgainRow />
      <StoreInformationSections
        store={store}
        brand={brand}
        details={details}
        theme={theme}
        onScroll={goToSection}
        onMarketplace={() => router.push("/")}
        onSearchAll={() => router.push("/?view=search")}
        onNotify={() => toast.success("We will notify you when it is available")}
        content={store.content}
        paymentMethods={offeredMethods(paymentQuery.data).map((method) => paymentLabel(method).label)}
      />
    </>
  );
}
