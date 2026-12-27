"use client";

import { useStoreOffers } from "@/modules/offers/hooks/useOffers";
import { useMemo } from "react";
import { useRouter } from "next/navigation";
import { toast } from "sonner";
import { useQuery } from "@tanstack/react-query";
import { useCategories, useProducts } from "@/shared/hooks/useCatalog";
import { listFeatured } from "@/modules/medicine/services/medicine.service";
import { offeredMethods, paymentLabel } from "@/modules/order/lib/checkout";
import { listPaymentMethods } from "@/modules/order/services/order.service";
import { useAuth } from "@/modules/auth/AuthProvider";
import { SectionRenderer } from "../sections/SectionRenderer";
import { homeLayout } from "../sections/layout";
import { StorePageEnd } from "../sections/infoSections";
import type { HomeContext } from "../sections/context";
import { StoreHomeSections, useCategoryCoverage } from "./StoreHomeSections";
import { useStoreShell } from "./StoreShell";
import { useT } from "@/i18n/LanguageProvider";

// The store's home page inside StoreShell: its sections in order (storefront plan §7), then the
// end of the page. A store that has not arranged its page gets today's layout.
export function StoreHome() {
  const t = useT();
  const router = useRouter();
  const { isAuthed } = useAuth();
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

  const records = store.content?.homepageSections;
  const sections = useMemo(() => homeLayout(records || [], new Date(), isAuthed), [records, isAuthed]);

  const liveOffers = useStoreOffers(store.code).offers.length;
  const ctx: HomeContext = {
    store,
    brand,
    details,
    theme,
    content: store.content,
    products,
    categories,
    offers: store.content?.offers || [],
    liveOffers,
    featuredProducts: featuredQuery.data || [],
    productsState,
    onRetryProducts: () => productsQuery.refetch(),
    catalogueCovered: productsState === "ready" && coverage.covered,
    categoryRows: <StoreHomeSections categories={categories} />,
    cartQty: cart.cartQty,
    onOpenMedicine: openMedicine,
    onAddToCart: cart.addToCart,
    wishlist,
    onToggleWishlist: toggleWishlist,
    onScroll: goToSection,
    onOpenCategory: openCategory,
    paymentMethods: offeredMethods(paymentQuery.data).map((method) => t(paymentLabel(method).label)),
    onMarketplace: () => router.push("/"),
    onSearchAll: () => router.push("/?view=search"),
    onNotify: () => toast.success(t("We will notify you when it is available")),
    signedIn: isAuthed,
  };

  return (
    <>
      <SectionRenderer sections={sections} ctx={ctx} />
      <StorePageEnd ctx={ctx} />
    </>
  );
}
