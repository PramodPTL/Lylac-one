"use client";

import { useRouter } from "next/navigation";
import { toast } from "sonner";
import { useCategories, useProducts } from "@/shared/hooks/useCatalog";
import { StoreCatalogSections } from "./StoreCatalogSections";
import { StoreInformationSections } from "./StoreInformationSections";
import { useStoreShell } from "./StoreShell";

// The store's home page inside StoreShell.
export function StoreHome() {
  const router = useRouter();
  const { store, brand, details, theme, cart, wishlist, toggleWishlist, openMedicine, openCategory, goToSection } =
    useStoreShell();
  const productsQuery = useProducts({ store: store.code, count: 24 });
  const categoriesQuery = useCategories(store.code);
  const products = productsQuery.data?.products || [];
  const categories = categoriesQuery.data || [];
  const productsState = productsQuery.isError ? "error" : productsQuery.isLoading ? "loading" : "ready";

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
      />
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
      />
    </>
  );
}
