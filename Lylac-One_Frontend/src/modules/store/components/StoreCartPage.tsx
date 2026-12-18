"use client";

import { useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { Minus, Plus, Tag, Trash2 } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { storePaths } from "@/lib/storeSlug";
import { cart as cartEngine } from "@/modules/cart/hooks/useCart";
import { errorMessage, formatMoney, totalLines } from "@/modules/cart/lib/cartEngine";
import { useStoreShell } from "./StoreShell";
import { StoreState } from "./StoreState";

// The store's cart (plan module 5.2): the backend cart's lines, its totals as the backend
// works them out, and promo codes the store set up. Nothing is priced in the browser.
export function StoreCartPage() {
  const router = useRouter();
  const { store, theme, cart } = useStoreShell();
  const state = cart.state;
  const [promo, setPromo] = useState("");
  const [applying, setApplying] = useState(false);
  const currency = store.currency;

  if (!state.ready) {
    return (
      <main className="container py-8">
        <StoreState kind="loading" theme={theme} title="Loading your cart" />
      </main>
    );
  }

  if (state.store && state.store.code !== store.code && state.lines.length > 0) {
    const otherName = state.store.name || "another pharmacy";
    const otherCart = state.store.slug ? storePaths.cart(state.store.slug) : null;
    return (
      <main className="container py-8 max-w-2xl">
        <h1 className="text-2xl md:text-3xl font-extrabold mb-4">Your cart</h1>
        <StoreState
          kind="empty"
          theme={theme}
          title={`Your cart has items from ${otherName}.`}
          detail={`A cart holds one pharmacy's items. Add something from ${store.name} to start a cart here.`}
          action={otherCart ? { label: `Open ${otherName}'s cart`, onClick: () => router.push(otherCart) } : undefined}
        />
      </main>
    );
  }

  const lines = state.lines
    .map((line) => ({ ...line, shown: state.pending[line.id] ?? line.quantity }))
    .filter((line) => line.shown > 0);

  if (lines.length === 0) {
    return (
      <main className="container py-8 max-w-2xl">
        <h1 className="text-2xl md:text-3xl font-extrabold mb-4">Your cart</h1>
        <StoreState
          kind="empty"
          theme={theme}
          title="Your cart is empty."
          detail={`Browse ${store.name} and add the items you need.`}
          action={{ label: "Continue shopping", onClick: () => router.push(storePaths.home(store.slug)) }}
        />
      </main>
    );
  }

  const saving = Object.keys(state.pending).length > 0;
  const applyPromo = async () => {
    setApplying(true);
    try {
      await cartEngine.applyPromo(promo);
      setPromo("");
      toast.success("Promo code applied");
    } catch (error) {
      toast.error(errorMessage(error, "That promo code cannot be used"));
    } finally {
      setApplying(false);
    }
  };

  return (
    <main className="container py-8">
      <h1 className="text-2xl md:text-3xl font-extrabold mb-1">Your cart</h1>
      <p className="text-sm text-muted-foreground mb-6">
        {cart.cartCount} {cart.cartCount === 1 ? "item" : "items"} from {store.name}
      </p>
      <div className="grid gap-6 lg:grid-cols-[1fr_360px]">
        <ul className="space-y-3" aria-label="Items in your cart">
          {lines.map((line) => (
            <li key={line.id} className="flex gap-4 rounded-2xl border bg-card p-4">
              <div className="w-20 h-20 shrink-0 overflow-hidden rounded-xl bg-muted">
                {line.image && (
                  // eslint-disable-next-line @next/next/no-img-element
                  <img src={line.image} alt={line.name} className="w-full h-full object-cover" />
                )}
              </div>
              <div className="flex-1 min-w-0">
                <p className="font-semibold truncate">{line.name}</p>
                <p className="text-sm text-muted-foreground">
                  {line.displayPrice || formatMoney(line.price, currency)} each
                </p>
                <div className="mt-3 flex items-center gap-3">
                  <div className="flex items-center rounded-full border">
                    <button
                      type="button"
                      aria-label={`One less ${line.name}`}
                      className="p-2"
                      onClick={() => cart.addToCart({ id: line.id, sku: line.sku, name: line.name }, -1)}
                    >
                      <Minus className="w-4 h-4" />
                    </button>
                    <span className="min-w-8 text-center font-semibold" aria-live="polite">
                      {line.shown}
                    </span>
                    <button
                      type="button"
                      aria-label={`One more ${line.name}`}
                      className="p-2"
                      onClick={() => cart.addToCart({ id: line.id, sku: line.sku, name: line.name }, 1)}
                    >
                      <Plus className="w-4 h-4" />
                    </button>
                  </div>
                  <button
                    type="button"
                    className="text-sm text-muted-foreground inline-flex items-center gap-1 hover:text-destructive"
                    onClick={() =>
                      cartEngine
                        .remove({ id: line.id, sku: line.sku })
                        .catch((error) => toast.error(errorMessage(error, "Could not remove the item")))
                    }
                  >
                    <Trash2 className="w-4 h-4" /> Remove
                  </button>
                </div>
              </div>
              <p className="font-semibold whitespace-nowrap">
                {line.shown === line.quantity
                  ? line.displaySubTotal || formatMoney(line.subTotal, currency)
                  : formatMoney(line.price * line.shown, currency)}
              </p>
            </li>
          ))}
        </ul>

        <aside className="rounded-2xl border bg-card p-5 h-fit space-y-4">
          <form
            className="flex gap-2"
            onSubmit={(event) => {
              event.preventDefault();
              if (promo.trim()) applyPromo();
            }}
          >
            <label htmlFor="promo" className="sr-only">
              Promo code
            </label>
            <Input
              id="promo"
              value={promo}
              onChange={(event) => setPromo(event.target.value)}
              placeholder="Promo code"
              autoComplete="off"
            />
            <Button type="submit" variant="outline" disabled={!promo.trim() || applying}>
              Apply
            </Button>
          </form>
          {state.promoCode && (
            <p className="text-sm inline-flex items-center gap-1" style={{ color: theme.primary }}>
              <Tag className="w-4 h-4" /> {state.promoCode} applied
            </p>
          )}
          <dl className="space-y-2 text-sm" aria-busy={saving}>
            {totalLines(state, currency).map((line) => (
              <div
                key={line.code}
                className={`flex justify-between ${line.grand ? "border-t pt-2 text-base font-bold" : ""}`}
              >
                <dt>{line.label}</dt>
                <dd>{line.amount}</dd>
              </div>
            ))}
          </dl>
          {saving && <p className="text-xs text-muted-foreground">Updating totals…</p>}
          {store.acceptingOrders === false ? (
            <p className="text-sm text-destructive">{store.name} is not taking orders right now.</p>
          ) : (
            <Button
              asChild
              className="w-full text-white"
              style={{ background: theme.primary }}
              aria-disabled={saving}
            >
              <Link href={storePaths.checkout(store.slug)}>Go to checkout</Link>
            </Button>
          )}
        </aside>
      </div>
    </main>
  );
}
