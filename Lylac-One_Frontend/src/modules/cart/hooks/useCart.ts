"use client";

import { useEffect, useSyncExternalStore } from "react";
import * as cartService from "@/modules/cart/services/cart.service";
import { createCartEngine, EMPTY_CART, type CartState } from "../lib/cartEngine";

const browserStorage = () => {
  try {
    return typeof window !== "undefined" ? window.localStorage : null;
  } catch {
    return null;
  }
};

/** The storefront's one cart (plan module 5.1). Every screen reads and changes it through here. */
export const cart = createCartEngine(
  {
    createCart: (args) => cartService.createCart(args),
    updateCartItem: (args) => cartService.updateCartItem(args),
    getCart: (code, store) => cartService.getCart(code, store),
    removeCartItem: (args) => cartService.removeCartItem(args),
    applyPromo: (args) => cartService.applyPromo(args),
  },
  browserStorage(),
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
