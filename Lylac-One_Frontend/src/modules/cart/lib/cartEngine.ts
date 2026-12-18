// One cart for the whole storefront, kept on the backend (plan module 5.1).
//
// The backend cart (Shopizer ShoppingCart) is the only cart. This module holds its last known
// state, persists the cart code and its store in localStorage, and sends every change through
// one queue, so two quick taps on "+" become two calls made one after the other: the second
// reads the quantity the first one saved, and only the first one creates the cart. The screen
// shows the quantity the customer asked for straight away (the optimistic quantity) and the
// backend's figures once the calls finish.
//
// PUT /api/v1/cart/{code} sets a line's quantity (0 removes it); POST /api/v1/cart creates
// the cart with its first line. A cart that was checked out (it has an order) or that the
// backend no longer knows (404) is forgotten and a new one starts on the next add.

import { fixImageUrl } from "@/lib/api";
import type { ReadableOrderTotal, ReadableShoppingCart } from "@/types/api";

export interface CartStoreRef {
  code: string;
  slug?: string | null;
  name?: string | null;
}

export interface CartProductRef {
  id: string | number;
  sku?: string | null;
  name?: string | null;
}

export interface CartLine {
  id: string;
  sku: string;
  name: string;
  image: string | null;
  /** Price of one unit, as a number. */
  price: number;
  /** Price of one unit as the store shows it. */
  displayPrice: string | null;
  quantity: number;
  subTotal: number;
  displaySubTotal: string | null;
}

export interface CartState {
  code: string | null;
  store: CartStoreRef | null;
  lines: CartLine[];
  subtotal: number;
  displaySubtotal: string | null;
  total: number;
  displayTotal: string | null;
  totals: ReadableOrderTotal[];
  promoCode: string | null;
  /** Quantities the customer asked for that the backend has not confirmed yet, by product id. */
  pending: Record<string, number>;
  /** True once the saved cart was read back (or there was none). */
  ready: boolean;
  loading: boolean;
  error: string | null;
}

export interface CartApi {
  createCart(args: { productSku: string; quantity: number; store?: string }): Promise<ReadableShoppingCart>;
  updateCartItem(args: { code: string; productSku: string; quantity: number; store?: string }): Promise<ReadableShoppingCart | null>;
  getCart(code: string, store?: string): Promise<ReadableShoppingCart | null>;
  removeCartItem(args: { code: string; sku: string; store?: string }): Promise<ReadableShoppingCart | null>;
  applyPromo(args: { code: string; promo: string; store?: string }): Promise<ReadableShoppingCart | null>;
}

export interface CartStorage {
  getItem(key: string): string | null;
  setItem(key: string, value: string): void;
  removeItem(key: string): void;
}

export const CART_CODE_KEY = "lylac-cart-code";
export const CART_STORE_KEY = "lylac-cart-store";
export const CART_STORE_INFO_KEY = "lylac-cart-store-info";
// The local carts the storefront kept before this module; they are dropped on first load.
export const LEGACY_CART_KEYS = ["lylac-cart", "lylac-current-store"];

export const EMPTY_CART: CartState = Object.freeze({
  code: null,
  store: null,
  lines: [],
  subtotal: 0,
  displaySubtotal: null,
  total: 0,
  displayTotal: null,
  totals: [],
  promoCode: null,
  pending: {},
  ready: false,
  loading: false,
  error: null,
}) as CartState;

const num = (value: unknown): number => {
  const n = typeof value === "number" ? value : Number(value);
  return Number.isFinite(n) ? n : 0;
};

function errorStatus(error: unknown): number | undefined {
  return typeof error === "object" && error !== null && "status" in error
    ? (error as { status?: number }).status
    : undefined;
}

export function errorMessage(error: unknown, fallback: string): string {
  if (typeof error === "object" && error !== null && "message" in error) {
    const message = (error as { message?: unknown }).message;
    if (typeof message === "string" && message.trim()) return message;
  }
  return fallback;
}

/** The backend cart's lines in the shape the screens use. */
export function cartLines(cart: ReadableShoppingCart | null | undefined): CartLine[] {
  return (cart?.products || [])
    .filter((item) => item && item.sku)
    .map((item) => ({
      id: String(item.id ?? item.sku),
      sku: String(item.sku),
      name: item.description?.name || String(item.sku),
      image: fixImageUrl(item.image?.imageUrl) || null,
      price: num(item.price),
      displayPrice: item.finalPrice || null,
      quantity: num(item.quantity),
      subTotal: num(item.subTotal),
      displaySubTotal: item.displaySubTotal || null,
    }));
}

export interface CartEngine {
  getState(): CartState;
  subscribe(listener: () => void): () => void;
  /** Reads the saved cart back from the backend once; later calls return the same promise. */
  init(): Promise<void>;
  load(): Promise<void>;
  /** Changes a product's quantity by delta in the given store's cart. */
  add(product: CartProductRef, store: CartStoreRef, delta: number): Promise<void>;
  remove(product: CartProductRef): Promise<void>;
  applyPromo(promo: string): Promise<void>;
  /** Forgets the cart (after checkout, or before starting one at another store). */
  reset(): void;
  /** The quantity to show for a product: the one asked for, else the backend's. */
  quantityOf(productId: string | number, storeCode?: string | null): number;
  /** Whether adding from this store would replace a cart of another store. */
  belongsToOtherStore(storeCode: string): boolean;
}

export function createCartEngine(api: CartApi, storage: CartStorage | null): CartEngine {
  let state: CartState = { ...EMPTY_CART };
  const listeners = new Set<() => void>();
  let queue: Promise<unknown> = Promise.resolve();
  const inFlight = new Map<string, number>();
  let initPromise: Promise<void> | null = null;

  const emit = (next: Partial<CartState>) => {
    state = { ...state, ...next };
    listeners.forEach((listener) => listener());
  };

  const safe = <T>(fn: () => T, fallback: T): T => {
    try {
      return fn();
    } catch {
      return fallback;
    }
  };

  const persist = (code: string | null, store: CartStoreRef | null) => {
    if (!storage) return;
    safe(() => {
      if (code && store) {
        storage.setItem(CART_CODE_KEY, code);
        storage.setItem(CART_STORE_KEY, store.code);
        storage.setItem(CART_STORE_INFO_KEY, JSON.stringify(store));
      } else {
        storage.removeItem(CART_CODE_KEY);
        storage.removeItem(CART_STORE_KEY);
        storage.removeItem(CART_STORE_INFO_KEY);
      }
    }, undefined);
  };

  const readSaved = (): { code: string | null; store: CartStoreRef | null } => {
    if (!storage) return { code: null, store: null };
    return safe(() => {
      LEGACY_CART_KEYS.forEach((key) => storage.removeItem(key));
      const code = storage.getItem(CART_CODE_KEY);
      const info = storage.getItem(CART_STORE_INFO_KEY);
      const parsed = info ? (JSON.parse(info) as CartStoreRef) : null;
      const storeCode = parsed?.code || storage.getItem(CART_STORE_KEY);
      return { code, store: storeCode ? { ...(parsed || {}), code: storeCode } : null };
    }, { code: null, store: null });
  };

  const clearedCart = (): Partial<CartState> => ({
    code: null,
    store: null,
    lines: [],
    subtotal: 0,
    displaySubtotal: null,
    total: 0,
    displayTotal: null,
    totals: [],
    promoCode: null,
  });

  /** Takes the backend's answer as the cart's state. */
  const apply = (cart: ReadableShoppingCart | null, store: CartStoreRef | null) => {
    if (!cart || !cart.code || cart.order) {
      persist(null, null);
      emit(clearedCart());
      return;
    }
    persist(cart.code, store);
    emit({
      code: cart.code,
      store,
      lines: cartLines(cart),
      subtotal: num(cart.subtotal),
      displaySubtotal: cart.displaySubTotal || null,
      total: num(cart.total),
      displayTotal: cart.displayTotal || null,
      totals: cart.totals || [],
      promoCode: cart.promoCode || null,
    });
  };

  const enqueue = <T>(task: () => Promise<T>): Promise<T> => {
    const run = queue.then(task, task);
    queue = run.catch(() => undefined);
    return run;
  };

  const serverQuantity = (id: string, sku?: string | null) =>
    state.lines.find((line) => line.id === id || (sku && line.sku === sku))?.quantity ?? 0;

  const settle = (key: string) => {
    const left = (inFlight.get(key) ?? 1) - 1;
    if (left > 0) {
      inFlight.set(key, left);
      return;
    }
    inFlight.delete(key);
    const pending = { ...state.pending };
    delete pending[key];
    emit({ pending });
  };

  const load = () =>
    enqueue(async () => {
      const saved = state.code ? { code: state.code, store: state.store } : readSaved();
      if (!saved.code) {
        emit({ ready: true });
        return;
      }
      emit({ loading: true, error: null });
      try {
        const cart = await api.getCart(saved.code, saved.store?.code);
        apply(cart, saved.store);
      } catch (error) {
        if (errorStatus(error) === 404) apply(null, null);
        else emit({ error: errorMessage(error, "Could not load your cart") });
      } finally {
        emit({ loading: false, ready: true });
      }
    });

  const engine: CartEngine = {
    getState: () => state,
    subscribe(listener) {
      listeners.add(listener);
      return () => listeners.delete(listener);
    },
    init() {
      if (!initPromise) initPromise = load();
      return initPromise;
    },
    load,
    add(product, store, delta) {
      const key = String(product.id);
      const sku = product.sku?.trim();
      if (!sku) return Promise.reject(new Error("This item cannot be ordered online yet."));
      if (!delta) return Promise.resolve();

      // Show the quantity asked for at once; the queue sends it to the backend in order.
      const sameStore = !state.store || state.store.code === store.code;
      const shown = state.pending[key] ?? (sameStore ? serverQuantity(key, sku) : 0);
      emit({ pending: { ...state.pending, [key]: Math.max(0, shown + delta) }, error: null });
      inFlight.set(key, (inFlight.get(key) ?? 0) + 1);

      return enqueue(async () => {
        try {
          if (state.store && state.store.code !== store.code) {
            // A cart belongs to one store (ADR 0005 covers carts across stores).
            if (state.lines.length > 0) {
              throw new Error(`Your cart has items from ${state.store.name || "another pharmacy"}.`);
            }
            persist(null, null);
            emit(clearedCart());
          }
          const next = Math.max(0, serverQuantity(key, sku) + delta);
          if (!state.code) {
            if (next === 0) return;
            apply(await api.createCart({ productSku: sku, quantity: next, store: store.code }), store);
            return;
          }
          try {
            const cart = await api.updateCartItem({ code: state.code, productSku: sku, quantity: next, store: store.code });
            apply(cart ?? (await api.getCart(state.code, store.code)), store);
          } catch (error) {
            if (errorStatus(error) !== 404 || next === 0) throw error;
            // The backend forgot the cart (checked out elsewhere, or expired): start a new one.
            apply(await api.createCart({ productSku: sku, quantity: next, store: store.code }), store);
          }
        } catch (error) {
          emit({ error: errorMessage(error, "Could not update your cart") });
          throw error;
        } finally {
          settle(key);
        }
      });
    },
    remove(product) {
      const key = String(product.id);
      const line = state.lines.find((item) => item.id === key || (product.sku && item.sku === product.sku));
      if (!line || !state.code) return Promise.resolve();
      emit({ pending: { ...state.pending, [key]: 0 }, error: null });
      inFlight.set(key, (inFlight.get(key) ?? 0) + 1);
      return enqueue(async () => {
        const code = state.code;
        const store = state.store;
        try {
          if (!code) return;
          const cart = await api.removeCartItem({ code, sku: line.sku, store: store?.code });
          apply(cart ?? (await api.getCart(code, store?.code)), store);
        } catch (error) {
          if (errorStatus(error) === 404) {
            apply(null, null);
            return;
          }
          emit({ error: errorMessage(error, "Could not remove the item") });
          throw error;
        } finally {
          settle(key);
        }
      });
    },
    applyPromo(promo) {
      const value = promo.trim();
      if (!value) return Promise.reject(new Error("Enter a promo code."));
      return enqueue(async () => {
        if (!state.code) throw new Error("Your cart is empty.");
        const store = state.store;
        const cart = await api.applyPromo({ code: state.code, promo: value, store: store?.code });
        apply(cart ?? (await api.getCart(state.code, store?.code)), store);
      });
    },
    reset() {
      persist(null, null);
      inFlight.clear();
      emit({ ...clearedCart(), pending: {}, error: null, ready: true });
    },
    quantityOf(productId, storeCode) {
      const key = String(productId);
      if (storeCode && state.store && state.store.code !== storeCode) return 0;
      return state.pending[key] ?? serverQuantity(key);
    },
    belongsToOtherStore(storeCode) {
      return !!state.store && state.store.code !== storeCode && state.lines.length > 0;
    },
  };
  return engine;
}

/** Number of items in the cart, counting the quantities still being saved. */
export function cartCount(state: CartState): number {
  const counted = new Set<string>();
  let total = 0;
  for (const line of state.lines) {
    counted.add(line.id);
    total += state.pending[line.id] ?? line.quantity;
  }
  for (const [id, quantity] of Object.entries(state.pending)) {
    if (!counted.has(id)) total += quantity;
  }
  return total;
}

export interface CartViewItem {
  id: string | number;
  sku: string;
  name: string;
  image: string | null;
  price: number;
  mrp: number;
  qty: number;
  isLive: true;
  storeCode: string | null;
  storeName: string | null;
}

/**
 * The cart as the marketplace screens list it ({ id, qty, ... }), with the quantities still
 * being saved. Product ids come back as numbers where they are numeric, as products have them.
 */
export function cartViewItems(state: CartState): CartViewItem[] {
  const toId = (key: string): string | number => (/^\d+$/.test(key) ? Number(key) : key);
  const items: CartViewItem[] = state.lines.map((line) => ({
    id: toId(line.id),
    sku: line.sku,
    name: line.name,
    image: line.image,
    price: line.price,
    mrp: line.price,
    qty: state.pending[line.id] ?? line.quantity,
    isLive: true,
    storeCode: state.store?.code ?? null,
    storeName: state.store?.name ?? null,
  }));
  return items.filter((item) => item.qty > 0);
}

/** An amount in the store's currency, e.g. ₹1,250.00; the plain number when the code is unknown. */
export function formatMoney(value: number | null | undefined, currency?: string | null): string {
  const amount = num(value);
  if (currency) {
    try {
      return new Intl.NumberFormat("en-IN", { style: "currency", currency }).format(amount);
    } catch {
      // an unknown currency code falls through to the plain number
    }
  }
  return amount.toFixed(2);
}

const TOTAL_LABELS: Record<string, string> = {
  "order.total.subtotal": "Subtotal",
  "order.total.shipping": "Delivery",
  "order.total.handling": "Handling",
  "order.total.tax": "Tax",
  "order.total.discount": "Discount",
  "order.total.total": "Total",
};

/** The backend's order total lines, labelled for the customer, the grand total last. */
export function totalLines(
  state: Pick<CartState, "totals" | "subtotal" | "total">,
  currency?: string | null,
): { code: string; label: string; amount: string; grand: boolean }[] {
  const source = state.totals.length
    ? state.totals
    : [
        { code: "order.total.subtotal", value: state.subtotal },
        { code: "order.total.total", value: state.total },
      ];
  return source
    .filter((line) => line && (line.code || line.title))
    .map((line) => {
      const code = String(line.code || line.title);
      const label =
        TOTAL_LABELS[code] ||
        (line.title && !line.title.includes(".") ? line.title : null) ||
        code.replace(/^order\.total\./, "").replace(/^\w/, (c) => c.toUpperCase());
      return {
        code,
        label,
        amount: line.text || formatMoney(line.value, currency),
        grand: code === "order.total.total",
      };
    })
    .sort((a, b) => Number(a.grand) - Number(b.grand));
}
