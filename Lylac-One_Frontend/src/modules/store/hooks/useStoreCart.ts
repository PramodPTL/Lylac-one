'use client';

import { useState } from 'react';
import { toast } from 'sonner';
import { cart as cartEngine, useCart } from '@/modules/cart/hooks/useCart';
import { cartCount, errorMessage, type CartProductRef } from '@/modules/cart/lib/cartEngine';

type StoreRef = { code: string; slug?: string | null; name?: string | null; acceptingOrders?: boolean };

// A store page's view of the one backend cart (plan module 5.1): it adds this store's
// products, and asks before replacing a cart that holds another store's items.
export function useStoreCart(store: StoreRef) {
  const state = useCart();
  const [pendingItem, setPendingItem] = useState<{ medicine: CartProductRef; delta: number } | null>(null);
  const storeRef = { code: store.code, slug: store.slug ?? null, name: store.name ?? null };

  const send = (medicine: CartProductRef, delta: number) => {
    const before = cartEngine.quantityOf(medicine.id, store.code);
    cartEngine
      .add(medicine, storeRef, delta)
      .then(() => {
        if (delta > 0 && before === 0) toast.success(`${medicine.name || 'Item'} added to cart`);
      })
      .catch((error) => toast.error(errorMessage(error, 'Could not update your cart')));
  };

  const addToCart = (medicine: CartProductRef, delta: number) => {
    if (delta > 0 && store.acceptingOrders === false) {
      toast.error(`${store.name} is not currently accepting orders`);
      return;
    }
    if (delta > 0 && cartEngine.belongsToOtherStore(store.code)) {
      setPendingItem({ medicine, delta });
      return;
    }
    send(medicine, delta);
  };

  const confirmSwitch = () => {
    if (!pendingItem) return;
    if (store.acceptingOrders === false) {
      toast.error(`${store.name} is not currently accepting orders`);
      setPendingItem(null);
      return;
    }
    // The other store's cart stays on the backend; this browser starts a new one here.
    cartEngine.reset();
    send(pendingItem.medicine, pendingItem.delta);
    setPendingItem(null);
  };

  const sameStore = !state.store || state.store.code === store.code;
  return {
    state,
    cartStoreName: state.store?.name || 'another pharmacy',
    cartCount: cartCount(state),
    pendingItem,
    setPendingItem,
    addToCart,
    confirmSwitch,
    cartQty: (id: string | number) => (sameStore ? cartEngine.quantityOf(id, store.code) : 0),
  };
}
