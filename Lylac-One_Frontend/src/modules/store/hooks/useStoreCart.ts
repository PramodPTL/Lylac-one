'use client';

import { toast } from 'sonner';
import { cart as cartEngine, useCart } from '@/modules/cart/hooks/useCart';
import { cartCount, type CartProductRef } from '@/modules/cart/lib/cartEngine';
import { failedChangeMessage } from '../lib/cartMessages';
import { addRefusal, canAddOneMore, REFUSAL_MESSAGES, type AddableProduct } from '@/modules/cart/lib/canAddToCart';
import { track } from '@/modules/analytics/lib/events';
import { useT } from "@/i18n/LanguageProvider";

type StoreRef = {
  code: string;
  slug?: string | null;
  name?: string | null;
  currency?: string | null;
  acceptingOrders?: boolean;
};

// A store page's view of the shared cart (plan modules 5.1 and 6.4): it adds this store's
// products to this store's cart. Items from other pharmacies stay in the cart beside them.
export function useStoreCart(
  store: StoreRef,
  options: {
    /** After an item goes into an empty cart: the shell opens the mini-cart on wide screens. */
    onFirstAdd?: () => void;
    /** The action on the "added to cart" message (phones). */
    addedAction?: { label: string; onClick: () => void };
  } = {},
) {
  const t = useT();
  const state = useCart();
  const storeRef = { code: store.code, slug: store.slug ?? null, name: store.name ?? null, currency: store.currency ?? null };

  const addToCart = (medicine: CartProductRef & Partial<AddableProduct>, delta: number) => {
    if (delta > 0 && store.acceptingOrders === false) {
      toast.error(t("{name} is not currently accepting orders", { name: store.name }));
      return;
    }
    const before = cartEngine.quantityOf(medicine.id, store.code);
    const cartWasEmpty = cartCount(cartEngine.getState()) === 0;
    // Shared add rule (Phase 1, 1.4): no add for an out-of-stock product, no line above the stock.
    if (delta > 0 && typeof medicine.inStock === 'boolean') {
      const product: AddableProduct = { inStock: medicine.inStock, sku: medicine.sku, stock: medicine.stock };
      const refusal = addRefusal(product);
      if (refusal) {
        toast.error(t(REFUSAL_MESSAGES[refusal]));
        return;
      }
      if (!canAddOneMore(product, before)) {
        toast.error(t('No more of this item is in stock'));
        return;
      }
    }
    cartEngine
      .add(medicine, storeRef, delta)
      .then(() => {
        // counted for the pharmacy's activity page while analytics are on (storefront plan R6)
        if (delta > 0) track(store.code, 'ADD_TO_CART', medicine.id);
        if (delta > 0 && before === 0) {
          toast.success(t('{name} added to cart', { name: medicine.name || t('Item') }), options.addedAction ? { action: options.addedAction } : undefined);
          if (cartWasEmpty) options.onFirstAdd?.();
        }
      })
      // The quantity goes back to the backend's; the message names the product (storefront plan §8.7).
      .catch((error) => toast.error(failedChangeMessage(medicine.name || t('This item'), error, t)));
  };

  return {
    state,
    cartCount: cartCount(state),
    addToCart,
    cartQty: (id: string | number) => cartEngine.quantityOf(id, store.code),
  };
}
