"use client";

import Link from "next/link";
import { Minus, Plus, Store } from "lucide-react";
import { toast } from "sonner";
import { SmartImage } from "@/shared/components/SmartImage";
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from "@/components/ui/sheet";
import { storePaths } from "@/lib/storeSlug";
import { cart as cartEngine, useCart } from "@/modules/cart/hooks/useCart";
import {
  filledCarts,
  formatMoney,
  goodsTotal,
  groupTotal,
  storeCartLines,
  totalLines,
  type StoreCart,
} from "@/modules/cart/lib/cartEngine";
import type { StoreTheme } from "../lib/storeExperience";
import { failedChangeMessage } from "../lib/cartMessages";
import { FreeDeliveryHint, type FreeDeliveryRule } from "./FreeDeliveryHint";
import { AppliedOffer } from "@/modules/offers/components/CartOfferBox";
import { useT } from "@/i18n/LanguageProvider";
import { soldAsText } from "@/modules/product/lib/productInfo";

export { failedChangeMessage };

/**
 * The mini-cart (storefront plan §8.7): a right-hand sheet on the shared cart, lines grouped by
 * pharmacy with steppers and the backend's totals, "View cart" and "Checkout". No second cart
 * state: it reads and changes the one cart engine. It is not modal, so the page stays usable.
 */
export function StoreMiniCart({
  open,
  onOpenChange,
  storeSlug,
  theme,
  freeDelivery,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  storeSlug: string;
  theme: StoreTheme;
  freeDelivery?: FreeDeliveryRule;
}) {
  const t = useT();
  const state = useCart();
  const carts = filledCarts(state);
  const saving = Object.keys(state.pending).length > 0;
  const currency = carts[0]?.store.currency || null;

  return (
    <Sheet open={open} onOpenChange={onOpenChange} modal={false}>
      <SheetContent side="right" className="w-full sm:max-w-md flex flex-col p-0" aria-describedby="mini-cart-summary">
        <SheetHeader className="p-5 pb-3 border-b border-border">
          <SheetTitle>{t("Your cart")}</SheetTitle>
          <SheetDescription id="mini-cart-summary">
            {carts.length === 0
              ? t("Your cart is empty.")
              : carts.length > 1
                ? t("Items from {count} pharmacies. Each pharmacy gets its own order.", { count: carts.length })
                : t("Items from {name}.", { name: carts[0].store.name || t("one pharmacy") })}
          </SheetDescription>
        </SheetHeader>
        <div className="flex-1 overflow-y-auto p-5 space-y-5">
          {carts.map((cart) => (
            <MiniCartGroup key={cart.store.code} cart={cart} theme={theme} freeDelivery={freeDelivery} />
          ))}
        </div>
        {carts.length > 0 && (
          <div className="border-t border-border p-5 space-y-3">
            <div className="flex justify-between text-base font-bold" aria-busy={saving}>
              <span>{t("Total")}</span>
              <span>{formatMoney(groupTotal(state), currency)}</span>
            </div>
            {saving && <p className="text-xs text-muted-foreground">{t("Updating totals…")}</p>}
            <div className="grid grid-cols-2 gap-3">
              <Link
                href={storePaths.cart(storeSlug)}
                onClick={() => onOpenChange(false)}
                className="flex h-11 items-center justify-center rounded-full border font-semibold"
                style={{ borderColor: theme.primary, color: theme.primary }}
              >
                {t("View cart")}
              </Link>
              <Link
                href={storePaths.checkout(storeSlug)}
                onClick={() => onOpenChange(false)}
                className="flex h-11 items-center justify-center rounded-full font-semibold"
                style={{ background: theme.primary, color: theme.onPrimary }}
              >
                {t("Checkout")}
              </Link>
            </div>
          </div>
        )}
      </SheetContent>
    </Sheet>
  );
}

function MiniCartGroup({ cart, theme, freeDelivery }: { cart: StoreCart; theme: StoreTheme; freeDelivery?: FreeDeliveryRule }) {
  const t = useT();
  const state = useCart();
  const lines = storeCartLines(state, cart);
  const currency = cart.store.currency || null;
  const change = (line: { id: string; sku: string; name: string }, delta: number) =>
    cartEngine
      .add({ id: line.id, sku: line.sku, name: line.name }, cart.store, delta)
      .catch((error) => toast.error(failedChangeMessage(line.name, error, t)));

  return (
    <section aria-labelledby={`mini-${cart.store.code}`} className="space-y-3">
      <h3 id={`mini-${cart.store.code}`} className="font-bold flex items-center gap-2">
        <Store className="w-4 h-4" style={{ color: theme.primary }} aria-hidden />
        {cart.store.name || cart.store.code}
      </h3>
      {freeDelivery && freeDelivery.storeCode === cart.store.code && (
        <FreeDeliveryHint rule={freeDelivery} subtotal={goodsTotal(cart)} currency={currency} />
      )}
      <ul className="space-y-3" aria-label={t("Items from {name} in the mini-cart", { name: cart.store.name || cart.store.code })}>
        {lines.map((line) => (
          <li key={line.id} className="flex gap-3">
            <div className="w-14 h-14 shrink-0 overflow-hidden rounded-xl bg-muted">
              <SmartImage src={line.image} alt="" className="w-full h-full object-contain" sizes="56px" />
            </div>
            <div className="flex-1 min-w-0">
              <p className="font-semibold text-sm line-clamp-2">{line.name}</p>
              {soldAsText(line.soldAs, t) && <p className="text-xs text-muted-foreground">{soldAsText(line.soldAs, t)}</p>}
              <p className="text-xs text-muted-foreground">{t("{displayPrice} each", { displayPrice: line.displayPrice || formatMoney(line.price, currency) })}</p>
              <div className="mt-1 inline-flex items-center rounded-full border">
                <button type="button" aria-label={t("One less {name}", { name: line.name })} className="h-11 w-11 flex items-center justify-center" onClick={() => change(line, -1)}>
                  <Minus className="w-4 h-4" />
                </button>
                <span className="min-w-6 text-center font-semibold" aria-live="polite">{line.quantity}</span>
                <button type="button" aria-label={t("One more {name}", { name: line.name })} className="h-11 w-11 flex items-center justify-center" onClick={() => change(line, 1)}>
                  <Plus className="w-4 h-4" />
                </button>
              </div>
            </div>
          </li>
        ))}
      </ul>
      <AppliedOffer cart={cart} removable />
      <dl className="space-y-1 text-sm border-t pt-2">
        {totalLines(cart, currency, t).map((line) => (
          <div key={line.code} className={`flex justify-between ${line.grand ? "font-bold" : ""}`}>
            <dt>{line.label}</dt>
            <dd>{line.amount}</dd>
          </div>
        ))}
      </dl>
    </section>
  );
}
