"use client";

import { SmartImage } from "@/shared/components/SmartImage";
import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { Minus, Plus, Store, Tag, Trash2 } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { storePaths } from "@/lib/storeSlug";
import { StoreState } from "@/modules/store/components/StoreState";
import { cart as cartEngine, useCart } from "../hooks/useCart";
import {
  cartCount,
  errorMessage,
  filledCarts,
  formatMoney,
  groupTotal,
  storeCartLines,
  totalLines,
  type CartState,
  type StoreCart,
} from "../lib/cartEngine";

export type CartTheme = { primary?: string; accent?: string; onPrimary?: string };
export const DEFAULT_THEME: CartTheme = { primary: "hsl(var(--primary))" };

// The shared cart (plan module 6.4, ADR 0018): every pharmacy's items, grouped by pharmacy,
// each group with that store's own totals and promo code as the backend works them out.
export function SharedCartPage({
  theme = DEFAULT_THEME,
  continueHref,
  checkoutHref,
}: {
  theme?: CartTheme;
  continueHref: string;
  checkoutHref: string;
}) {
  const router = useRouter();
  const state = useCart();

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
      <main className="container py-8 max-w-2xl">
        <h1 className="text-2xl md:text-3xl font-extrabold mb-4">Your cart</h1>
        <StoreState
          kind="empty"
          theme={theme}
          title="Your cart is empty."
          detail="Browse a pharmacy and add the items you need."
          action={{ label: "Continue shopping", onClick: () => router.push(continueHref) }}
        />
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
      <div className="grid gap-6 lg:grid-cols-[1fr_360px]">
        <div className="space-y-6">
          {carts.map((cart) => (
            <StoreCartGroup key={cart.store.code} cart={cart} state={state} theme={theme} />
          ))}
        </div>
        <aside className="rounded-2xl border bg-card p-5 h-fit space-y-4">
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
    </main>
  );
}

function StoreCartGroup({ cart, state, theme }: { cart: StoreCart; state: CartState; theme: CartTheme }) {
  const [promo, setPromo] = useState("");
  const [applying, setApplying] = useState(false);
  const currency = cart.store.currency || null;
  const lines = storeCartLines(state, cart);
  const storeRef = cart.store;
  const promoId = `promo-${cart.store.code}`;

  const change = (line: { id: string; sku: string; name: string }, delta: number) =>
    cartEngine
      .add({ id: line.id, sku: line.sku, name: line.name }, storeRef, delta)
      .catch((error) => toast.error(errorMessage(error, "Could not update your cart")));

  const applyPromo = async () => {
    setApplying(true);
    try {
      await cartEngine.applyPromo(cart.store.code, promo);
      setPromo("");
      toast.success("Promo code applied");
    } catch (error) {
      toast.error(errorMessage(error, "That promo code cannot be used"));
    } finally {
      setApplying(false);
    }
  };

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
                {line.image && (
                  <SmartImage src={line.image} alt={line.name} className="w-full h-full object-cover" sizes="64px" />
                )}
              </div>
              <div className="flex-1 min-w-0">
                <p className="font-semibold truncate">{line.name}</p>
                <p className="text-sm text-muted-foreground">
                  {line.displayPrice || formatMoney(line.price, currency)} each
                </p>
                <div className="mt-2 flex items-center gap-3">
                  <div className="flex items-center rounded-full border">
                    <button type="button" aria-label={`One less ${line.name}`} className="p-2" onClick={() => change(line, -1)}>
                      <Minus className="w-4 h-4" />
                    </button>
                    <span className="min-w-8 text-center font-semibold" aria-live="polite">
                      {line.quantity}
                    </span>
                    <button type="button" aria-label={`One more ${line.name}`} className="p-2" onClick={() => change(line, 1)}>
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
      <form
        className="flex gap-2"
        onSubmit={(event) => {
          event.preventDefault();
          if (promo.trim()) applyPromo();
        }}
      >
        <label htmlFor={promoId} className="sr-only">
          Promo code for {cart.store.name || cart.store.code}
        </label>
        <Input
          id={promoId}
          value={promo}
          onChange={(event) => setPromo(event.target.value)}
          placeholder="Promo code"
          autoComplete="off"
        />
        <Button type="submit" variant="outline" disabled={!promo.trim() || applying}>
          Apply
        </Button>
      </form>
      {cart.promoCode && (
        <p className="text-sm inline-flex items-center gap-1" style={{ color: theme.primary }}>
          <Tag className="w-4 h-4" /> {cart.promoCode} applied
        </p>
      )}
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
