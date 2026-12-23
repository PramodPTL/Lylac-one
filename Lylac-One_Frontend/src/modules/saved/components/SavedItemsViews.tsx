"use client";
import { SmartImage } from "@/shared/components/SmartImage";
import { Header } from "@/modules/customer/components/SettingsView";
import { Button } from "@/components/ui/button";
import { Trash2, Heart } from "lucide-react";
import { MedicineCard } from "@/modules/store/components/Cards";
import { StoreState } from "@/modules/store/components/StoreState";
import { useSavedProducts, type SavedProduct } from "@/modules/saved/hooks/useSavedProducts";
import type { ReactNode } from "react";
import { useQuery } from "@tanstack/react-query";
import { toast } from "sonner";
import { getStore } from "@/modules/store/services/store.service";
import { canAddToCart } from "@/modules/cart/lib/canAddToCart";
import type { AddToCart } from "@/modules/marketplace/screenProps";
import type { CartViewItem } from "@/modules/cart/lib/cartEngine";
import type { ProductId, SavedRef } from "@/modules/saved/lib/savedItems";

interface SavedListProps {
  onBack: () => void;
  addToCart: AddToCart;
  cart: CartViewItem[];
}

// Saved products loaded from the backend (plan module 7.2).
function SavedProductsState({
  loading,
  failed,
  retry,
  count,
  emptyTitle,
  emptyDetail,
  icon,
}: {
  loading: boolean;
  failed: boolean;
  retry: () => void;
  count: number;
  emptyTitle: string;
  emptyDetail?: string;
  icon: ReactNode;
}) {
  if (loading && count === 0) return <StoreState kind="loading" title="Loading your saved items" />;
  if (failed && count === 0) return <StoreState kind="error" title="Your saved items could not be loaded" onRetry={retry} />;
  return (
    <div className="text-center py-16">
      <div className="w-20 h-20 rounded-full bg-accent mx-auto flex items-center justify-center mb-3">{icon}</div>
      <h3 className="font-bold text-lg">{emptyTitle}</h3>
      {emptyDetail && <p className="text-sm text-muted-foreground mt-1">{emptyDetail}</p>}
    </div>
  );
}

export function WishlistView({
  onBack,
  wishlist,
  addToCart,
  cart,
  removeFromWishlist,
  onOpenMedicine,
}: SavedListProps & {
  wishlist: SavedRef[];
  removeFromWishlist: (id: ProductId) => void;
  onOpenMedicine: (id: ProductId, storeCode?: string | null) => void;
}) {
  const { products: items, missing, loading, failed, retry } = useSavedProducts(wishlist);
  return (
    <div className="pb-24 md:pb-8">
      <Header title={`Wishlist (${items.length})`} onBack={onBack} />
      <div className="container py-4">
        {missing.length > 0 && (
          <div className="mb-4 rounded-xl border border-border p-3 text-sm flex items-center justify-between gap-3">
            <span>
              {missing.length === 1
                ? "One saved item is no longer sold by its pharmacy."
                : `${missing.length} saved items are no longer sold by their pharmacies.`}
            </span>
            <Button size="sm" variant="outline" onClick={() => missing.forEach((ref) => removeFromWishlist(ref.id))}>
              Remove
            </Button>
          </div>
        )}
        {items.length === 0 ? (
          <SavedProductsState
            loading={loading}
            failed={failed}
            retry={retry}
            count={items.length}
            emptyTitle="Your wishlist is empty"
            emptyDetail="Tap the heart on a product to save it"
            icon={<Heart className="w-10 h-10 text-primary" />}
          />
        ) : (
          <div className="space-y-6">
            {groupByPharmacy(items).map((group) => (
              <WishlistGroup
                key={group.storeCode ?? "default"}
                storeCode={group.storeCode}
                items={group.items}
                cart={cart}
                addToCart={addToCart}
                onOpenMedicine={onOpenMedicine}
                removeFromWishlist={removeFromWishlist}
              />
            ))}
          </div>
        )}
      </div>
    </div>
  );
}

/** The wishlist split by the pharmacy each product came from, in the list's order (Phase 2a, 2.1). */
export function groupByPharmacy(items: SavedProduct[]): { storeCode: string | null; items: SavedProduct[] }[] {
  const groups: { storeCode: string | null; items: SavedProduct[] }[] = [];
  for (const item of items) {
    const code = item.storeCode ? item.storeCode.toUpperCase() : null;
    const group = groups.find((g) => g.storeCode === code);
    if (group) group.items.push(item);
    else groups.push({ storeCode: code, items: [item] });
  }
  return groups;
}

function WishlistGroup({
  storeCode,
  items,
  cart,
  addToCart,
  onOpenMedicine,
  removeFromWishlist,
}: {
  storeCode: string | null;
  items: SavedProduct[];
  cart: CartViewItem[];
  addToCart: AddToCart;
  onOpenMedicine: (id: ProductId, storeCode?: string | null) => void;
  removeFromWishlist: (id: ProductId) => void;
}) {
  const store = useQuery({
    queryKey: ["store", storeCode],
    queryFn: () => getStore(storeCode as string),
    enabled: !!storeCode,
    staleTime: 5 * 60_000,
  });
  const name = store.data?.name || storeCode || "Pharmacy";
  const inCart = (m: SavedProduct) => cart.find((c) => String(c.id) === String(m.id))?.qty || 0;
  // A cart started from here is named after its pharmacy, not its code.
  const withStore = (m: SavedProduct) => (store.data?.name ? { ...m, storeName: store.data.name } : m);
  // Add every product that can go into the cart now and is not there yet (2.3); the wishlist keeps them.
  const addAll = () => {
    const closed = store.data?.acceptingOrders === false;
    const addable = items.filter((m) => inCart(m) === 0 && canAddToCart(m, closed ? { acceptingOrders: false } : null));
    const skipped = items.filter((m) => inCart(m) === 0 && !addable.includes(m));
    addable.forEach((m) => addToCart(withStore(m), 1));
    if (addable.length === 0) {
      toast.info(closed ? `${name} is not taking orders right now.` : "Nothing more from this pharmacy can go into your cart now.");
    } else {
      toast.success(
        `${addable.length} added to your ${name} cart.` +
          (skipped.length > 0 ? ` Not added: ${skipped.map((m) => m.name).join(", ")} (out of stock).` : ""),
      );
    }
  };
  return (
    <section aria-label={`Saved from ${name}`}>
      <div className="flex items-center justify-between gap-3 mb-2">
        <h2 className="font-semibold">{name}</h2>
        <Button size="sm" variant="outline" onClick={addAll}>
          Add all to cart
        </Button>
      </div>
      <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 gap-3">
        {items.map((m) => (
          <div key={m.id} className="relative">
            <MedicineCard
              medicine={m}
              cartQty={inCart(m)}
              onAdd={() => addToCart(withStore(m), 1)}
              onInc={() => addToCart(withStore(m), 1)}
              onDec={() => addToCart(withStore(m), -1)}
              onClick={() => onOpenMedicine(m.id, m.storeCode)}
            />
            <button
              onClick={() => removeFromWishlist(m.id)}
              aria-label={`Remove ${m.name} from wishlist`}
              className="absolute top-2 right-2 w-8 h-8 rounded-full bg-card shadow-lg flex items-center justify-center hover:bg-destructive hover:text-white transition"
            >
              <Trash2 className="w-3.5 h-3.5" />
            </button>
          </div>
        ))}
      </div>
    </section>
  );
}

// ===== Compare & Recently Viewed =====
export function CompareView({
  onBack,
  compareRefs,
  removeCompare,
  addToCart,
}: SavedListProps & { compareRefs: SavedRef[]; removeCompare: (id: ProductId) => void }) {
  const { products: items, loading, failed, retry } = useSavedProducts(compareRefs);
  return (
    <div className="pb-24 md:pb-8">
      <Header title={`Compare (${items.length})`} onBack={onBack} />
      <div className="container py-4">
        {items.length === 0 ? (
          <SavedProductsState
            loading={loading}
            failed={failed}
            retry={retry}
            count={items.length}
            emptyTitle="Nothing to compare yet"
            emptyDetail="Add products to compare their price and details side by side."
            icon={<span className="text-3xl">⚖️</span>}
          />
        ) : (
          <div className="overflow-x-auto no-scrollbar">
            <div className="min-w-full inline-block">
              <table className="w-full border-separate border-spacing-0">
                <thead>
                  <tr>
                    <th className="text-left p-3 text-xs font-bold text-muted-foreground uppercase sticky left-0 bg-background z-10 border-b border-border">
                      Attribute
                    </th>
                    {items.map((m) => (
                      <th
                        key={m.id}
                        className="p-3 min-w-[220px] border-b border-border"
                      >
                        <div className="relative rounded-xl bg-muted p-3">
                          <button
                            onClick={() => removeCompare(m.id)}
                            aria-label={`Remove ${m.name} from compare`}
                            className="absolute -top-2 -right-2 w-6 h-6 rounded-full bg-destructive text-white flex items-center justify-center text-xs"
                          >
                            ×
                          </button>
                          <div className="aspect-square w-24 mx-auto rounded-lg overflow-hidden mb-2">
                            <SmartImage src={m.image} alt="" className="w-full h-full object-cover" sizes="96px" />
                          </div>
                          <div className="font-semibold text-sm">{m.name}</div>
                          <div className="text-xs text-muted-foreground">
                            {m.brand}
                          </div>
                        </div>
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {(
                    [
                      [
                        "Price",
                        (m) => (
                          <span className="font-bold text-lg">
                            ₹{m.price}{" "}
                            <span className="text-xs font-normal text-muted-foreground line-through">
                              ₹{m.mrp}
                            </span>
                          </span>
                        ),
                      ],
                      [
                        "Discount",
                        (m) => (
                          <span className="text-success font-semibold">
                            {m.discount}% OFF
                          </span>
                        ),
                      ],
                      [
                        "Rating",
                        (m) =>
                          m.reviews > 0 ? (
                            <span>
                              ⭐ {m.rating} ({m.reviews})
                            </span>
                          ) : (
                            <span className="text-sm text-muted-foreground">No reviews yet</span>
                          ),
                      ],
                      [
                        "Pack",
                        (m) => <span className="text-sm">{m.pack}</span>,
                      ],
                      [
                        "Composition",
                        (m) => <span className="text-sm">{m.composition}</span>,
                      ],
                      [
                        "Uses",
                        (m) => (
                          <span className="text-sm text-muted-foreground">
                            {m.uses}
                          </span>
                        ),
                      ],
                      [
                        "Manufacturer",
                        (m) => (
                          <span className="text-sm">{m.manufacturer}</span>
                        ),
                      ],
                    ] as [string, (medicine: SavedProduct) => React.ReactNode][]
                  ).map(([label, render]) => (
                    <tr key={label} className="border-b border-border">
                      <td className="p-3 text-sm font-semibold sticky left-0 bg-background z-10">
                        {label}
                      </td>
                      {items.map((m) => (
                        <td key={m.id} className="p-3 align-top">
                          {render(m)}
                        </td>
                      ))}
                    </tr>
                  ))}
                  <tr>
                    <td className="p-3 sticky left-0 bg-background z-10"></td>
                    {items.map((m) => (
                      <td key={m.id} className="p-3">
                        <Button
                          size="sm"
                          className="rounded-full w-full"
                          onClick={() => addToCart(m, 1)}
                        >
                          Add to Cart
                        </Button>
                      </td>
                    ))}
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}

export function RecentlyViewedView({
  onBack,
  recentRefs,
  addToCart,
  cart,
  onOpenMedicine,
}: SavedListProps & { recentRefs: SavedRef[]; onOpenMedicine: (id: ProductId, storeCode?: string | null) => void }) {
  const { products: items, loading, failed, retry } = useSavedProducts(recentRefs);
  return (
    <div className="pb-24 md:pb-8">
      <Header title={`Recently Viewed (${items.length})`} onBack={onBack} />
      <div className="container py-4">
        {items.length === 0 ? (
          <SavedProductsState
            loading={loading}
            failed={failed}
            retry={retry}
            count={items.length}
            emptyTitle="Nothing viewed yet"
            icon={<span className="text-3xl">👁️</span>}
          />
        ) : (
          <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 gap-3">
            {items.map((m) => (
              <MedicineCard
                key={m.id}
                medicine={m}
                cartQty={cart.find((c) => String(c.id) === String(m.id))?.qty || 0}
                onAdd={() => addToCart(m, 1)}
                onInc={() => addToCart(m, 1)}
                onDec={() => addToCart(m, -1)}
                onClick={() => onOpenMedicine(m.id, m.storeCode)}
              />
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
