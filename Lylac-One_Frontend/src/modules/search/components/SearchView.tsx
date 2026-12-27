"use client";
import { useCallback, useEffect, useState } from "react";
import {
  Search,
  X,
  TrendingUp,
  Clock,
  ArrowLeft,
  SlidersHorizontal,
} from "lucide-react";
import { Input } from "@/components/ui/input";
import { Button } from "@/components/ui/button";
import {
  Sheet,
  SheetContent,
  SheetHeader,
  SheetTitle,
  SheetTrigger,
} from "@/components/ui/sheet";
import { Checkbox } from "@/components/ui/checkbox";
import { Slider } from "@/components/ui/slider";
import { TRENDING_SEARCHES } from "@/lib/constants/mockData";
import { previewScreensOn } from "@/lib/previewScreens";
import { usePersistedState } from "@/hooks/usePersistedState";
import { readRecentSearches, rememberSearch, RECENT_SEARCHES_KEY } from "@/modules/search/lib/recentSearches";
import { useOpenCategory } from "@/modules/marketplace/hooks/useOpenCategory";
import {
  MedicineCard,
  StoreCard,
  CategoryCard,
} from "../../store/components/Cards";
import { useLiveStore, useCategories } from "@/hooks/useCatalog";
import { STORE_CODE } from "@/lib/api";
import { viewingStore } from "@/lib/storeContext";
import { StoreState } from "@/modules/store/components/StoreState";
import { filterProducts, PRICE_SLIDER_MAX } from "@/modules/search/lib/filterProducts";
import { DEFAULT_SEARCH, type SearchState } from "@/modules/search/lib/searchQuery";
import { useProductSearch } from "@/modules/search/hooks/useProductSearch";
import { PRODUCT_SORTS, SORT_LABELS } from "@/modules/store/lib/listQuery";
import type { ScreenProps } from "@/modules/marketplace/screenProps";
import type { ProductId } from "@/modules/saved/lib/savedItems";
import { useT } from "@/i18n/LanguageProvider";

/** How long the typing pauses before the search is sent (ADR 0050). */
const TYPING_PAUSE_MS = 300;

export function SearchView({
  onBack,
  onAddToCart,
  cart,
  onOpenMedicine,
  onOpenStore,
  initial = DEFAULT_SEARCH,
  onStateChange,
}: Pick<ScreenProps, "onBack" | "onAddToCart" | "cart" | "onOpenMedicine" | "onOpenStore"> & {
  /** The search in the address when the screen opens. */
  initial?: SearchState;
  /** Called with the search once the typing pauses or a filter changes, to keep it in the address. */
  onStateChange?: (state: SearchState) => void;
}) {
  const t = useT();
  const [query, setQuery] = useState(initial.q);
  const [showFilters, setShowFilters] = useState(false);
  const [filters, setFilters] = useState({
    rx: false,
    inStock: initial.inStock,
    priceRange: [initial.minPrice, initial.maxPrice],
    discount: 0,
  });
  const [sort, setSort] = useState<SearchState["sort"]>(initial.sort);
  // the words sent to the API, once the typing pauses
  const [sentQuery, setSentQuery] = useState(initial.q);
  useEffect(() => {
    const timer = setTimeout(() => setSentQuery(query.trim()), TYPING_PAUSE_MS);
    return () => clearTimeout(timer);
  }, [query]);
  const search: SearchState = {
    q: sentQuery,
    inStock: filters.inStock,
    minPrice: filters.priceRange[0],
    maxPrice: filters.priceRange[1],
    sort,
  };
  const searchKey = JSON.stringify(search);
  useEffect(() => {
    onStateChange?.(JSON.parse(searchKey) as SearchState);
    // eslint-disable-next-line react-hooks/exhaustive-deps -- the callback changes on every render of the app
  }, [searchKey]);
  const [savedSearches, setSavedSearches] = usePersistedState<unknown>(RECENT_SEARCHES_KEY, []);
  const recentSearches = readRecentSearches(savedSearches);
  const remember = () => setSavedSearches((list: unknown) => rememberSearch(list, query));
  const categoriesQuery = useCategories(STORE_CODE);
  const popularCategories = (categoriesQuery.data ?? []).slice(0, 12);
  const clearQuery = useCallback(() => setQuery(""), []);
  const openCategory = useOpenCategory(clearQuery);
  // The store is part of the query, so another pharmacy's cached list is never shown (and
  // then added to this pharmacy's cart).
  const searchStore = viewingStore.get() || STORE_CODE;
  const productsQuery = useProductSearch(searchStore, search);
  const storeQuery = useLiveStore(STORE_CODE);

  const getQty = (id: ProductId) => cart.find((c) => String(c.id) === String(id))?.qty || 0;

  // name, stock, price and sort are applied by the API; prescription and discount have no API filter,
  // so they narrow the pages already loaded
  const filteredMeds = filterProducts(productsQuery.products, { ...filters, inStock: false, priceRange: [0, PRICE_SLIDER_MAX] });
  const narrowedHere = filters.rx || filters.discount > 0;

  const filteredStores =
    storeQuery.data &&
    (!query || storeQuery.data.name.toLowerCase().includes(query.toLowerCase()))
      ? [storeQuery.data]
      : [];

  return (
    <div className="pb-24 md:pb-8 min-h-screen bg-background">
      <div className="sticky top-0 z-30 bg-background border-b border-border">
        <div className="container flex items-center gap-2 py-3">
          <button aria-label={t("Back")}
            onClick={onBack}
            className="p-2 -ml-2 rounded-full hover:bg-muted"
          >
            <ArrowLeft className="w-5 h-5" />
          </button>
          <div className="flex-1 relative">
            <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
            <Input
              autoFocus
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === "Enter") remember();
              }}
              aria-label={t("Search medicines, brands and stores")}
              placeholder={t("Search medicines, brands, stores…")}
              className="pl-10 pr-9 h-11 rounded-full bg-muted/50 border-none focus-visible:ring-primary"
            />
            {query && (
              <button aria-label={t("Clear search")}
                onClick={() => setQuery("")}
                className="absolute right-3 top-1/2 -translate-y-1/2 p-1 rounded-full hover:bg-muted"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            )}
          </div>
          <Sheet open={showFilters} onOpenChange={setShowFilters}>
            <SheetTrigger asChild>
              <Button aria-label={t("Filters")}
                variant="outline"
                size="icon"
                className="rounded-full shrink-0"
              >
                <SlidersHorizontal className="w-4 h-4" />
              </Button>
            </SheetTrigger>
            <SheetContent
              side="right"
              className="w-full sm:max-w-md overflow-y-auto"
            >
              <SheetHeader>
                <SheetTitle>{t("Filters")}</SheetTitle>
              </SheetHeader>
              <div className="mt-6 space-y-6">
                <div>
                  <h4 className="font-semibold mb-3">{t("Price Range")}</h4>
                  <Slider
                    value={filters.priceRange}
                    onValueChange={(v) =>
                      setFilters({ ...filters, priceRange: v })
                    }
                    min={0}
                    max={PRICE_SLIDER_MAX}
                    step={10}
                  />
                  <div className="flex justify-between mt-2 text-sm text-muted-foreground">
                    <span>₹{filters.priceRange[0]}</span>
                    <span>₹{filters.priceRange[1]}{filters.priceRange[1] >= PRICE_SLIDER_MAX ? "+" : ""}</span>
                  </div>
                </div>
                <div className="space-y-3">
                  <h4 className="font-semibold">{t("Availability")}</h4>
                  <label className="flex items-center gap-2 text-sm">
                    <Checkbox
                      checked={filters.inStock}
                      onCheckedChange={(c) =>
                        setFilters({ ...filters, inStock: c === true })
                      }
                    />{" "}{t("In Stock only")}
                  </label>
                  <label className="flex items-center gap-2 text-sm">
                    <Checkbox
                      checked={filters.rx}
                      onCheckedChange={(c) =>
                        setFilters({ ...filters, rx: c === true })
                      }
                    />{" "}{t("Prescription Required")}
                  </label>
                </div>
                <div>
                  <h4 className="font-semibold mb-3">{t("Sort by")}</h4>
                  <div className="grid grid-cols-2 gap-2">
                    {(["", ...PRODUCT_SORTS] as const).map((value) => (
                      <button
                        key={value || "recommended"}
                        aria-pressed={sort === value}
                        onClick={() => setSort(value)}
                        className={`px-3 py-2 rounded-lg text-xs font-medium border ${sort === value ? "bg-primary text-primary-foreground border-primary" : "border-border hover:bg-muted"}`}
                      >
                        {t(SORT_LABELS[value])}
                      </button>
                    ))}
                  </div>
                </div>
                <div>
                  <h4 className="font-semibold mb-3">{t("Discount")}</h4>
                  <div className="grid grid-cols-4 gap-2">
                    {[0, 10, 20, 30].map((d) => (
                      <button
                        key={d}
                        onClick={() => setFilters({ ...filters, discount: d })}
                        className={`px-3 py-2 rounded-lg text-xs font-medium border ${filters.discount === d ? "bg-primary text-primary-foreground border-primary" : "border-border hover:bg-muted"}`}
                      >
                        {d === 0 ? t("Any") : `${d}%+`}
                      </button>
                    ))}
                  </div>
                </div>
                <Button
                  onClick={() => setShowFilters(false)}
                  className="w-full rounded-full"
                >
                  {t("Apply Filters")}
                </Button>
              </div>
            </SheetContent>
          </Sheet>
        </div>
      </div>

      {!query ? (
        <div className="container py-6 space-y-6">
          {recentSearches.length > 0 && (
            <div>
              <div className="flex items-center gap-2 mb-3">
                <Clock className="w-4 h-4 text-muted-foreground" />
                <h3 className="font-semibold text-sm text-muted-foreground uppercase">
                  {t("Recent")}
                </h3>
              </div>
              <div className="flex flex-wrap gap-2">
                {recentSearches.map((s) => (
                  <button
                    key={s}
                    onClick={() => setQuery(s)}
                    className="px-3 py-1.5 rounded-full bg-muted text-sm hover:bg-accent hover:text-primary"
                  >
                    {s}
                  </button>
                ))}
              </div>
            </div>
          )}
          {/* Trending searches are sample data until the backend counts searches (plan module 7.1). */}
          {previewScreensOn() && (
            <div>
              <div className="flex items-center gap-2 mb-3">
                <TrendingUp className="w-4 h-4 text-secondary" />
                <h3 className="font-semibold text-sm text-muted-foreground uppercase">
                  Trending
                </h3>
              </div>
              <div className="flex flex-wrap gap-2">
                {TRENDING_SEARCHES.map((s) => (
                  <button
                    key={s}
                    onClick={() => setQuery(s)}
                    className="px-3 py-1.5 rounded-full bg-accent text-primary text-sm font-medium hover:bg-primary hover:text-primary-foreground"
                  >
                    {s}
                  </button>
                ))}
              </div>
            </div>
          )}
          {popularCategories.length > 0 && (
          <div>
            <h3 className="font-semibold mb-3">{t("Popular Categories")}</h3>
            <div className="grid grid-cols-4 sm:grid-cols-6 gap-4">
              {popularCategories.map((c) => (
                <CategoryCard
                  key={c.id ?? c.code}
                  category={{ ...c, icon: "Pill", color: "bg-accent text-primary" }}
                  onClick={() => openCategory(c.id)}
                />
              ))}
            </div>
          </div>
          )}
        </div>
      ) : (
        <div className="container py-4">
          <div className="text-sm text-muted-foreground mb-3">
            {t.rich('Showing {medicines} medicines & {stores} stores for "{query}"', {
              medicines: narrowedHere ? filteredMeds.length : productsQuery.total,
              stores: filteredStores.length,
              query: <span className="font-semibold text-foreground">{query}</span>,
            })}
          </div>
          {filteredStores.length > 0 && (
            <div className="mb-6">
              <h3 className="font-semibold mb-3">{t("Pharmacies")}</h3>
              <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-4 gap-3">
                {filteredStores.slice(0, 4).map((p) => (
                  <StoreCard
                    key={p.id}
                    store={p}
                    onClick={() => onOpenStore(p.slug)}
                  />
                ))}
              </div>
            </div>
          )}
          <div>
            <h3 className="font-semibold mb-3">
              {t("Medicines ({count})", { count: narrowedHere ? filteredMeds.length : productsQuery.total })}
            </h3>
            <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 gap-3">
              {filteredMeds.map((m) => (
                <MedicineCard
                  key={m.id}
                  medicine={m}
                  cartQty={getQty(m.id)}
                  onAdd={() => onAddToCart(m, 1)}
                  onInc={() => onAddToCart(m, 1)}
                  onDec={() => onAddToCart(m, -1)}
                  onClick={() => {
                    remember();
                    onOpenMedicine(m.id, searchStore);
                  }}
                />
              ))}
            </div>
            {productsQuery.hasMore && (
              <div className="mt-6 text-center">
                <Button
                  variant="outline"
                  className="rounded-full h-11"
                  disabled={productsQuery.loadingMore}
                  onClick={() => productsQuery.more()}
                >
                  {productsQuery.loadingMore ? t("Loading...") : t("Show more medicines")}
                </Button>
              </div>
            )}
            {productsQuery.isLoading && <StoreState kind="loading" title={t("Searching")} />}
            {productsQuery.isError && (
              <StoreState kind="error" title={t("Search is not available right now.")} onRetry={() => productsQuery.refetch()} />
            )}
            {!productsQuery.isLoading && !productsQuery.isError && !productsQuery.hasMore && sentQuery === query.trim() && filteredMeds.length === 0 && (
              <div className="text-center py-16 text-muted-foreground">
                <Search className="w-12 h-12 mx-auto opacity-30 mb-3" />
                <p>{t("No medicines found. Try a different search.")}</p>
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
