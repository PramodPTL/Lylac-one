'use client';

import { toast } from 'sonner';
import { cart as cartEngine, useCart } from '@/modules/cart/hooks/useCart';
import { cartCount, errorMessage, type CartProductRef } from '@/modules/cart/lib/cartEngine';
import { addRefusal, canAddOneMore, REFUSAL_MESSAGES, type AddableProduct } from '@/modules/cart/lib/canAddToCart';

type StoreRef = {
  code: string;
  slug?: string | null;
  name?: string | null;
  currency?: string | null;
  acceptingOrders?: boolean;
};

// A store page's view of the shared cart (plan modules 5.1 and 6.4): it adds this store's
// products to this store's cart. Items from other pharmacies stay in the cart beside them.
export function useStoreCart(store: StoreRef) {
  const state = useCart();
  const storeRef = { code: store.code, slug: store.slug ?? null, name: store.name ?? null, currency: store.currency ?? null };

  const addToCart = (medicine: CartProductRef & Partial<AddableProduct>, delta: number) => {
    if (delta > 0 && store.acceptingOrders === false) {
      toast.error(`${store.name} is not currently accepting orders`);
      return;
    }
    const before = cartEngine.quantityOf(medicine.id, store.code);
    // Shared add rule (Phase 1, 1.4): no add for an out-of-stock product, no line above the stock.
    if (delta > 0 && typeof medicine.inStock === 'boolean') {
      const product: AddableProduct = { inStock: medicine.inStock, sku: medicine.sku, stock: medicine.stock };
      const refusal = addRefusal(product);
      if (refusal) {
        toast.error(REFUSAL_MESSAGES[refusal]);
        return;
      }
      if (!canAddOneMore(product, before)) {
        toast.error('No more of this item is in stock');
        return;
      }
    }
    cartEngine
      .add(medicine, storeRef, delta)
      .then(() => {
        if (delta > 0 && before === 0) toast.success(`${medicine.name || 'Item'} added to cart`);
      })
      .catch((error) => toast.error(errorMessage(error, 'Could not update your cart')));
  };

  return {
    state,
    cartCount: cartCount(state),
    addToCart,
    cartQty: (id: string | number) => cartEngine.quantityOf(id, store.code),
  };
}
