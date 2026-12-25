"use client";

import type { ReactNode } from "react";
import { SmartImage } from "@/shared/components/SmartImage";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { Minus, Plus, Store, Trash2 } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { CartOfferBox } from "@/modules/offers/components/CartOfferBox";
import { storePaths } from "@/lib/storeSlug";
import { StoreState } from "@/modules/store/components/StoreState";
import { useSavedForLater, type SavedForLaterApi } from "@/modules/saved/hooks/useAccountLists";
import { useSavedProducts } from "@/modules/saved/hooks/useSavedProducts";
import { canAddToCart } from "./../lib/canAddToCart";
import { FreeDeliveryHint, type FreeDeliveryRule } from "@/modules/store/components/FreeDeliveryHint";
import { failedChangeMessage } from "@/modules/store/lib/cartMessages";
import { cart as cartEngine, useCart } from "../hooks/useCart";
import {
  cartCount,
  errorMessage,
  filledCarts,
  formatMoney,
  groupTotal,
  storeCartLines,
  goodsTotal,
  totalLines,
  type CartState,
  type StoreCart,
} from "../lib/cartEngine";

export type CartTheme = { primary?: string; accent?: string; onPrimary?: string };
export const DEFAULT_THEME: CartTheme = { primary: "hsl(var(--primary))" };

// The shared cart (plan module 6.4, ADR 0018): every pharmacy's items, grouped by pharmacy,
// each group with that store's own totals as the backend works them out. The offer box is shown
// only while offers are switched on (storefront plan R3, ADR 0044).
export function SharedCartPage({
  theme = DEFAULT_THEME,
  continueHref,
  checkoutHref,
  emptyExtras,
  freeDelivery,
}: {
  theme?: CartTheme;
  continueHref: string;
  checkoutHref: string;
  /** Under an empty cart: the store's own rows (buy again, recently viewed, featured), §8.7. */
  emptyExtras?: ReactNode;
  /** The store's free-delivery amount, shown in that store's group only. */
  freeDelivery?: FreeDeliveryRule;
}) {
  const router = useRouter();
  const state = useCart();
  // Lines put aside (Phase 2a, 2.6): on the account when signed in, on this device otherwise.
  const later = useSavedForLater();

  if (!state.ready) {
    return (
      <main className="container py-8">
        <StoreState kind="loading" theme={theme} title="Loading your cart" />
      </main>
    );
  }

  const carts = filledCarts(state);
  if (carts.length === 0) {
    return (
      <main className="container py-8">
        <div className="max-w-2xl">
        <h1 className="text-2xl md:text-3xl font-extrabold mb-4">Your cart</h1>
        <StoreState
          kind="empty"
          theme={theme}
          title="Your cart is empty."
          detail="Browse a pharmacy and add the items you need."
          action={{ label: "Continue shopping", onClick: () => router.push(continueHref) }}
        />
        <SavedForLater later={later} state={state} theme={theme} />
        </div>
        {emptyExtras}
      </main>
    );
  }

  const count = cartCount(state);
  const saving = Object.keys(state.pending).length > 0;
  const currency = carts[0].store.currency || null;
  return (
    <main className="container py-8">
      <h1 className="text-2xl md:text-3xl font-extrabold mb-1">Your cart</h1>
      <p className="text-sm text-muted-foreground mb-6">
        {count} {count === 1 ? "item" : "items"}
        {carts.length > 1 ? ` from ${carts.length} pharmacies. Each pharmacy gets its own order.` : ` from ${carts[0].store.name || "one pharmacy"}`}
      </p>
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-[minmax(0,1fr)_360px]">
        <div className="space-y-6">
          {carts.map((cart) => (
            <StoreCartGroup key={cart.store.code} cart={cart} state={state} theme={theme} later={later} freeDelivery={freeDelivery} />
          ))}
          <SavedForLater later={later} state={state} theme={theme} />
        </div>
        <aside className="rounded-2xl border bg-card p-5 h-fit space-y-4 lg:sticky lg:top-24">
          <h2 className="font-bold">Summary</h2>
          <dl className="space-y-2 text-sm" aria-busy={saving}>
            {carts.map((cart) => (
              <div key={cart.store.code} className="flex justify-between gap-3">
                <dt className="truncate">{cart.store.name || cart.store.code}</dt>
                <dd>{cart.displayTotal || formatMoney(cart.total, cart.store.currency)}</dd>
              </div>
            ))}
            <div className="flex justify-between border-t pt-2 text-base font-bold">
              <dt>Total</dt>
              <dd>{formatMoney(groupTotal(state), currency)}</dd>
            </div>
          </dl>
          {saving && <p className="text-xs text-muted-foreground">Updating totals…</p>}
          <Button asChild className="w-full text-white" style={{ background: theme.primary, color: theme.onPrimary }} aria-disabled={saving}>
            <Link href={checkoutHref}>Go to checkout</Link>
          </Button>
        </aside>
      </div>
      {/* Phones: the total and the way on stay in view while the list scrolls (§8.7). */}
      <div className="lg:hidden h-20" aria-hidden />
      <div className="lg:hidden fixed inset-x-0 bottom-0 z-40 border-t bg-background/95 backdrop-blur px-4 py-3 flex items-center justify-between gap-3">
        <p className="text-sm">
          Total <span className="font-bold text-base">{formatMoney(groupTotal(state), currency)}</span>
        </p>
        <Button asChild className="h-11 rounded-full text-white" style={{ background: theme.primary, color: theme.onPrimary }} aria-disabled={saving}>
          <Link href={checkoutHref}>Checkout</Link>
        </Button>
      </div>
    </main>
  );
}

function StoreCartGroup({
  cart,
  state,
  theme,
  later,
  freeDelivery,
}: {
  cart: StoreCart;
  state: CartState;
  theme: CartTheme;
  later: SavedForLaterApi;
  freeDelivery?: FreeDeliveryRule;
}) {
  const currency = cart.store.currency || null;
  const lines = storeCartLines(state, cart);
  const storeRef = cart.store;

  const change = (line: { id: string; sku: string; name: string }, delta: number) =>
    cartEngine
      .add({ id: line.id, sku: line.sku, name: line.name }, storeRef, delta)
      // the line goes back to the backend's quantity; the message names the product (§8.7)
      .catch((error) => toast.error(failedChangeMessage(line.name, error)));

  return (
    <section className="rounded-2xl border bg-card p-4 space-y-4" aria-labelledby={`cart-${cart.store.code}`}>
      <h2 id={`cart-${cart.store.code}`} className="font-bold flex items-center gap-2">
        <Store className="w-4 h-4" style={{ color: theme.primary }} />
        {cart.store.slug ? (
          <Link href={storePaths.home(cart.store.slug)} className="hover:underline">
            {cart.store.name || cart.store.code}
          </Link>
        ) : (
          cart.store.name || cart.store.code
        )}
      </h2>
      <ul className="space-y-3" aria-label={`Items from ${cart.store.name || cart.store.code}`}>
        {lines.map((line) => {
          const saved = cart.lines.find((item) => item.id === line.id);
          return (
            <li key={line.id} className="flex gap-4">
              <div className="w-16 h-16 shrink-0 overflow-hidden rounded-xl bg-muted">
                <SmartImage src={line.image} alt="" className="w-full h-full object-cover" sizes="64px" />
              </div>
              <div className="flex-1 min-w-0">
                <p className="font-semibold line-clamp-2">{line.name}</p>
                <p className="text-sm text-muted-foreground">
                  {line.displayPrice || formatMoney(line.price, currency)} each
                </p>
                <div className="mt-2 flex flex-wrap items-center gap-x-3 gap-y-1">
                  <div className="flex items-center rounded-full border">
                    <button type="button" aria-label={`One less ${line.name}`} className="h-11 w-11 inline-flex items-center justify-center" onClick={() => change(line, -1)}>
                      <Minus className="w-4 h-4" />
                    </button>
                    <span className="min-w-8 text-center font-semibold" aria-live="polite">
                      {line.quantity}
                    </span>
                    <button type="button" aria-label={`One more ${line.name}`} className="h-11 w-11 inline-flex items-center justify-center" onClick={() => change(line, 1)}>
                      <Plus className="w-4 h-4" />
                    </button>
                  </div>
                  <button
                    type="button"
                    className="text-sm text-muted-foreground inline-flex items-center gap-1 hover:text-destructive"
                    onClick={() =>
                      cartEngine
                        .remove({ id: line.id, sku: line.sku }, cart.store.code)
                        .catch((error) => toast.error(errorMessage(error, "Could not remove the item")))
                    }
                  >
                    <Trash2 className="w-4 h-4" /> Remove
                  </button>
                  <button
                    type="button"
                    className="text-sm text-muted-foreground hover:underline"
                    aria-label={`Save for later: ${line.name}`}
                    onClick={async () => {
                      // Saved first, then taken out of the cart, so a failure never loses the line.
                      try {
                        await later.save({ id: line.id, storeCode: cart.store.code, quantity: line.quantity });
                      } catch (error) {
                        toast.error(errorMessage(error, "This item could not be saved for later."));
                        return;
                      }
                      cartEngine
                        .remove({ id: line.id, sku: line.sku }, cart.store.code)
                        .then(() => toast.success(`${line.name} saved for later`))
                        .catch((error) => toast.error(errorMessage(error, "Saved for later, but it is still in your cart.")));
                    }}
                  >
                    Save for later
                  </button>
                </div>
              </div>
              <p className="font-semibold whitespace-nowrap">
                {saved && saved.quantity === line.quantity
                  ? saved.displaySubTotal || formatMoney(saved.subTotal, currency)
                  : formatMoney(line.price * line.quantity, currency)}
              </p>
            </li>
          );
        })}
      </ul>
      {freeDelivery && freeDelivery.storeCode === cart.store.code && (
        <FreeDeliveryHint rule={freeDelivery} subtotal={goodsTotal(cart)} currency={currency} />
      )}
      <CartOfferBox cart={cart} accent={theme.primary} />
      <dl className="space-y-1 text-sm border-t pt-3">
        {totalLines(cart, currency).map((line) => (
          <div key={line.code} className={`flex justify-between ${line.grand ? "font-bold" : ""}`}>
            <dt>{line.label}</dt>
            <dd>{line.amount}</dd>
          </div>
        ))}
      </dl>
    </section>
  );
}

/** The lines put aside, under the cart; they do not count in any total (2.6). */
function SavedForLater({ later, state, theme }: { later: SavedForLaterApi; state: CartState; theme: CartTheme }) {
  const { products, missing } = useSavedProducts(later.refs);
  if (later.refs.length === 0) return null;
  const quantityOf = (id: string | number) => later.refs.find((ref) => String(ref.id) === String(id))?.quantity ?? 1;
  const moveToCart = async (product: (typeof products)[number]) => {
    const code = product.storeCode || "";
    const store = state.carts.find((cart) => cart.store.code === code)?.store || { code, name: null, slug: null, currency: null };
    try {
      await cartEngine.add(product, store, quantityOf(product.id));
    } catch (error) {
      toast.error(errorMessage(error, `${product.name} could not go back into your cart. It stays saved.`));
      return;
    }
    await later.remove(product.id).catch(() => undefined);
    toast.success(`${product.name} moved to your cart`);
  };
  return (
    <section className="rounded-2xl border bg-card p-4 space-y-3" aria-labelledby="saved-for-later">
      <h2 id="saved-for-later" className="font-bold">
        Saved for later ({later.refs.length})
      </h2>
      <p className="text-xs text-muted-foreground">These are not in your cart and not in any total.</p>
      <ul className="space-y-3">
        {products.map((product) => (
          <li key={`${product.storeCode}-${product.id}`} className="flex gap-4 items-center">
            <div className="w-12 h-12 shrink-0 overflow-hidden rounded-xl bg-muted">
              <SmartImage src={product.image} alt="" className="w-full h-full object-cover" sizes="48px" />
            </div>
            <div className="flex-1 min-w-0">
              <p className="font-semibold line-clamp-2">{product.name}</p>
              <p className="text-sm text-muted-foreground">Quantity {quantityOf(product.id)}</p>
            </div>
            <div className="flex flex-col gap-1 items-end">
              <Button
                size="sm"
                variant="outline"
                disabled={!canAddToCart(product)}
                onClick={() => moveToCart(product)}
                aria-label={canAddToCart(product) ? `Move ${product.name} to cart` : `${product.name} is out of stock`}
                style={{ borderColor: theme.primary }}
              >
                {canAddToCart(product) ? "Move to cart" : "Out of stock"}
              </Button>
              <button
                type="button"
                className="text-xs text-muted-foreground hover:text-destructive"
                aria-label={`Remove ${product.name} from saved for later`}
                onClick={() => later.remove(product.id).catch(() => toast.error("Could not remove it."))}
              >
                Remove
              </button>
            </div>
          </li>
        ))}
        {missing.map((ref) => (
          <li key={`missing-${ref.id}`} className="flex justify-between text-sm text-muted-foreground">
            <span>An item its pharmacy no longer sells.</span>
            <button type="button" className="hover:text-destructive" onClick={() => later.remove(ref.id).catch(() => undefined)}>
              Remove
            </button>
          </li>
        ))}
      </ul>
    </section>
  );
}
