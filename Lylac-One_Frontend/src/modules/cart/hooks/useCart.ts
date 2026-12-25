"use client";

import { useEffect, useSyncExternalStore } from "react";
import * as cartService from "@/modules/cart/services/cart.service";
import { removePromo } from "@/modules/offers/services/offers.service";
import { trackShopInteraction } from "@/modules/shop-history/lib/track";
import { createCartEngine, EMPTY_CART, type CartState } from "../lib/cartEngine";

const browserStorage = () => {
  try {
    return typeof window !== "undefined" ? window.localStorage : null;
  } catch {
    return null;
  }
};

/** The storefront's shared cart: one backend cart per pharmacy (plan modules 5.1 and 6.2). Every screen reads and changes it through here. */
export const cart = createCartEngine(
  {
    createCart: (args) => cartService.createCart(args),
    updateCartItem: (args) => cartService.updateCartItem(args),
    getCart: (code, store) => cartService.getCart(code, store),
    removeCartItem: (args) => cartService.removeCartItem(args),
    applyPromo: (args) => cartService.applyPromo(args),
    removePromo: (args) => removePromo({ base: cartService.cartBase(), ...args }),
    claimCart: (code, store) => cartService.claimCart(code, store),
    listAccountCarts: () => cartService.listAccountCarts(),
  },
  browserStorage(),
  (storeCode) => trackShopInteraction(storeCode, "ADD_TO_CART"),
);

const serverState = (): CartState => EMPTY_CART;

/** The cart's current state; reads the saved cart back the first time a screen uses it. */
export function useCart(): CartState {
  const state = useSyncExternalStore(cart.subscribe, cart.getState, serverState);
  useEffect(() => {
    cart.init().catch(() => undefined);
  }, []);
  return state;
}
