// The storefront's shared cart, kept on the backend (plan modules 5.1 and 6.2, ADR 0018).
//
// The shared cart is a group of ordinary backend carts (Shopizer ShoppingCart), one per
// pharmacy. This module holds their last known state, persists each cart's code and store in
// localStorage, and sends every change through one queue, so two quick taps on "+" become two
// calls made one after the other: the second reads the quantity the first one saved, and only
// the first one creates the store's cart. The screen shows the quantity the customer asked for
// straight away (the optimistic quantity) and the backend's figures once the calls finish.
//
// PUT /api/v1/cart/{code} sets a line's quantity (0 removes it); POST /api/v1/cart creates
// a store's cart with its first line. A cart that was checked out (it has an order, or the
// backend answers 409) or that the backend no longer knows (404) is forgotten and a new one
// starts on the next add.
//
// Signed in, the carts belong to the account (ADR 0042): at sign-in, syncAccount claims each
// cart this device holds (the backend merges it into the account's cart for that pharmacy) and
// then takes the account's open carts, so a cart started on another device shows here too.

import { fixImageUrl } from "@/lib/api";
import type { ReadableAccountCart, ReadableCartOffer, ReadableClaimedCart, ReadableOrderTotal, ReadableShoppingCart, ReadableSoldAs } from "@/types/api";
import { type Translate, english, msg } from "@/i18n/translate";

export interface CartStoreRef {
  code: string;
  slug?: string | null;
  name?: string | null;
  currency?: string | null;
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
  /** What one item is (units plan, phase 5); null without unit setup. */
  soldAs: ReadableSoldAs | null;
}

/** The saved carts: a JSON list of { code, store }, one per pharmacy. */
export const CARTS_KEY = "lylac-carts";
// The one-store cart of plan phase 5; it moves into the list on first load.
export const CART_CODE_KEY = "lylac-cart-code";
export const CART_STORE_KEY = "lylac-cart-store";
export const CART_STORE_INFO_KEY = "lylac-cart-store-info";
// The local carts the storefront kept before plan phase 5; they are dropped on first load.
export const LEGACY_CART_KEYS = ["lylac-cart", "lylac-current-store"];

/** One pharmacy's backend cart. */
export interface StoreCart {
  code: string;
  store: CartStoreRef;
  lines: CartLine[];
  subtotal: number;
  displaySubtotal: string | null;
  total: number;
  displayTotal: string | null;
  totals: ReadableOrderTotal[];
  promoCode: string | null;
  /** What the offer code gives now (storefront plan R3); null without one or while offers are off. */
  offer: ReadableCartOffer | null;
}

export interface CartState {
  /** One cart per pharmacy, in the order they were started. */
  carts: StoreCart[];
  /** Quantities the customer asked for that the backend has not confirmed yet, by pendingKey. */
  pending: Record<string, number>;
  /** True once the saved carts were read back (or there were none). */
  ready: boolean;
  loading: boolean;
  error: string | null;
}

export const EMPTY_CART: CartState = Object.freeze({
  carts: [],
  pending: {},
  ready: false,
  loading: false,
  error: null,
}) as CartState;

/** The key of a product's optimistic quantity: the same product id can exist in two stores. */
export const pendingKey = (storeCode: string, productId: string | number) => `${storeCode}|${productId}`;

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
      soldAs: item.soldAs ?? null,
    }));
}

export interface CartApi {
  createCart(args: { productSku: string; quantity: number; store?: string }): Promise<ReadableShoppingCart>;
  updateCartItem(args: { code: string; productSku: string; quantity: number; store?: string }): Promise<ReadableShoppingCart | null>;
  getCart(code: string, store?: string): Promise<ReadableShoppingCart | null>;
  removeCartItem(args: { code: string; sku: string; store?: string }): Promise<ReadableShoppingCart | null>;
  applyPromo(args: { code: string; promo: string; store?: string }): Promise<ReadableShoppingCart | null>;
  /** Takes the offer code off (storefront plan R3). */
  removePromo?(args: { code: string; store: string }): Promise<ReadableShoppingCart | null>;
  /** Signed in only: makes a device cart the account's (or merges it into the account's cart). */
  claimCart?(code: string, store: string): Promise<ReadableClaimedCart>;
  /** Signed in only: the account's open carts. */
  listAccountCarts?(): Promise<ReadableAccountCart[]>;
}

/** What syncAccount changed, for a message to the customer. */
export interface AccountSyncResult {
  /** Device carts that were merged into the account's cart of the same pharmacy. */
  merged: number;
  /** Products whose quantity was lowered to the stock on hand while merging. */
  reduced: string[];
  /** Account carts (started on another device) that this device did not hold. */
  added: number;
}

export interface CartStorage {
  getItem(key: string): string | null;
  setItem(key: string, value: string): void;
  removeItem(key: string): void;
}

export interface CartEngine {
  getState(): CartState;
  subscribe(listener: () => void): () => void;
  /** Reads the saved carts back from the backend once; later calls return the same promise. */
  init(): Promise<void>;
  /** Reads every saved cart again from the backend. */
  load(): Promise<void>;
  /** Changes a product's quantity by delta in the given store's cart. */
  add(product: CartProductRef, store: CartStoreRef, delta: number): Promise<void>;
  remove(product: CartProductRef, storeCode: string): Promise<void>;
  applyPromo(storeCode: string, promo: string): Promise<void>;
  removePromo(storeCode: string): Promise<void>;
  /** Forgets one store's cart (after its order was placed). */
  forget(storeCode: string): void;
  /** Forgets every cart (on sign-out). */
  reset(): void;
  /** Signed in: claims this device's carts for the account, then shows the account's open carts. */
  syncAccount(): Promise<AccountSyncResult>;
  /** The store's cart, if it has one. */
  cartFor(storeCode: string): StoreCart | undefined;
  /** The quantity to show for a product in a store: the one asked for, else the backend's. */
  quantityOf(productId: string | number, storeCode: string): number;
}

interface SavedCart {
  code: string;
  store: CartStoreRef;
}

export function createCartEngine(
  api: CartApi,
  storage: CartStorage | null,
  /** Told after the backend has added something to a store's cart. */
  onAdded?: (storeCode: string) => void,
): CartEngine {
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

  const persist = (carts: StoreCart[]) => {
    if (!storage) return;
    safe(() => {
      if (carts.length) {
        storage.setItem(CARTS_KEY, JSON.stringify(carts.map(({ code, store }) => ({ code, store }))));
      } else {
        storage.removeItem(CARTS_KEY);
      }
    }, undefined);
  };

  const readSaved = (): SavedCart[] => {
    if (!storage) return [];
    return safe(() => {
      LEGACY_CART_KEYS.forEach((key) => storage.removeItem(key));
      const raw = storage.getItem(CARTS_KEY);
      const saved: SavedCart[] = raw ? (JSON.parse(raw) as SavedCart[]) : [];
      // Move the phase 5 one-store cart into the list.
      const oldCode = storage.getItem(CART_CODE_KEY);
      if (oldCode) {
        const info = storage.getItem(CART_STORE_INFO_KEY);
        const parsed = info ? (JSON.parse(info) as CartStoreRef) : null;
        const storeCode = parsed?.code || storage.getItem(CART_STORE_KEY);
        if (storeCode && !saved.some((cart) => cart.store?.code === storeCode)) {
          saved.push({ code: oldCode, store: { ...(parsed || {}), code: storeCode } });
        }
      }
      [CART_CODE_KEY, CART_STORE_KEY, CART_STORE_INFO_KEY].forEach((key) => storage.removeItem(key));
      return saved.filter((cart) => cart && cart.code && cart.store?.code);
    }, []);
  };

  const without = (storeCode: string) => state.carts.filter((cart) => cart.store.code !== storeCode);

  /** Takes the backend's answer as the store's cart. */
  const apply = (storeRef: CartStoreRef, cart: ReadableShoppingCart | null) => {
    const others = without(storeRef.code);
    if (!cart || !cart.code || cart.order) {
      persist(others);
      emit({ carts: others });
      return;
    }
    const previous = state.carts.find((item) => item.store.code === storeRef.code);
    const next: StoreCart = {
      code: cart.code,
      store: { ...(previous?.store || {}), ...storeRef },
      lines: cartLines(cart),
      subtotal: num(cart.subtotal),
      displaySubtotal: cart.displaySubTotal || null,
      total: num(cart.total),
      displayTotal: cart.displayTotal || null,
      totals: cart.totals || [],
      promoCode: cart.promoCode || null,
      offer: cart.offer || null,
    };
    // Keep the cart's place in the list.
    const carts = previous
      ? state.carts.map((item) => (item.store.code === storeRef.code ? next : item))
      : [...state.carts, next];
    persist(carts);
    emit({ carts });
  };

  const enqueue = <T>(task: () => Promise<T>): Promise<T> => {
    const run = queue.then(task, task);
    queue = run.catch(() => undefined);
    return run;
  };

  const cartOf = (storeCode: string) => state.carts.find((cart) => cart.store.code === storeCode);

  const serverQuantity = (storeCode: string, id: string, sku?: string | null) =>
    cartOf(storeCode)?.lines.find((line) => line.id === id || (sku && line.sku === sku))?.quantity ?? 0;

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
      const saved: SavedCart[] = state.carts.length
        ? state.carts.map(({ code, store }) => ({ code, store }))
        : readSaved();
      if (!saved.length) {
        emit({ ready: true });
        return;
      }
      emit({ loading: true, error: null });
      try {
        for (const item of saved) {
          try {
            apply(item.store, await api.getCart(item.code, item.store.code));
          } catch (error) {
            if (errorStatus(error) === 404) apply(item.store, null);
            else {
              // Keep the cart we know; it is read again on the next load.
              if (!cartOf(item.store.code)) {
                const carts = [...state.carts, { ...emptyStoreCart(item) }];
                emit({ carts });
              }
              emit({ error: errorMessage(error, msg("Could not load your cart")) });
            }
          }
        }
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
      const key = pendingKey(store.code, product.id);
      const id = String(product.id);
      const sku = product.sku?.trim();
      if (!sku) return Promise.reject(new Error("This item cannot be ordered online yet."));
      if (!delta) return Promise.resolve();

      // Show the quantity asked for at once; the queue sends it to the backend in order.
      const shown = state.pending[key] ?? serverQuantity(store.code, id, sku);
      emit({ pending: { ...state.pending, [key]: Math.max(0, shown + delta) }, error: null });
      inFlight.set(key, (inFlight.get(key) ?? 0) + 1);

      const saved = enqueue(async () => {
        try {
          const next = Math.max(0, serverQuantity(store.code, id, sku) + delta);
          const current = cartOf(store.code);
          if (!current) {
            if (next === 0) return;
            apply(store, await api.createCart({ productSku: sku, quantity: next, store: store.code }));
            return;
          }
          try {
            const cart = await api.updateCartItem({ code: current.code, productSku: sku, quantity: next, store: store.code });
            apply(store, cart ?? (await api.getCart(current.code, store.code)));
          } catch (error) {
            const status = errorStatus(error);
            if ((status !== 404 && status !== 409) || next === 0) throw error;
            // The backend forgot the cart, or it was ordered elsewhere (409): start a new one.
            apply(store, await api.createCart({ productSku: sku, quantity: next, store: store.code }));
          }
        } catch (error) {
          emit({ error: errorMessage(error, msg("Could not update your cart")) });
          throw error;
        } finally {
          settle(key);
        }
      });
      if (delta < 0 || !onAdded) return saved;
      return saved.then(() => {
        try {
          onAdded(store.code);
        } catch {
          // The item is in the cart; a listener must not report the add as failed.
        }
      });
    },
    remove(product, storeCode) {
      const key = pendingKey(storeCode, product.id);
      const current = cartOf(storeCode);
      const line = current?.lines.find((item) => item.id === String(product.id) || (product.sku && item.sku === product.sku));
      if (!line || !current) return Promise.resolve();
      emit({ pending: { ...state.pending, [key]: 0 }, error: null });
      inFlight.set(key, (inFlight.get(key) ?? 0) + 1);
      return enqueue(async () => {
        const cart = cartOf(storeCode);
        try {
          if (!cart) return;
          const answer = await api.removeCartItem({ code: cart.code, sku: line.sku, store: storeCode });
          apply(cart.store, answer ?? (await api.getCart(cart.code, storeCode)));
        } catch (error) {
          if (errorStatus(error) === 404 && cart) {
            apply(cart.store, null);
            return;
          }
          emit({ error: errorMessage(error, msg("Could not remove the item")) });
          throw error;
        } finally {
          settle(key);
        }
      });
    },
    applyPromo(storeCode, promo) {
      const value = promo.trim();
      if (!value) return Promise.reject(new Error("Enter a promo code."));
      return enqueue(async () => {
        const cart = cartOf(storeCode);
        if (!cart) throw new Error("Your cart is empty.");
        const answer = await api.applyPromo({ code: cart.code, promo: value, store: storeCode });
        apply(cart.store, answer ?? (await api.getCart(cart.code, storeCode)));
      });
    },
    removePromo(storeCode) {
      return enqueue(async () => {
        const cart = cartOf(storeCode);
        if (!cart || !api.removePromo) return;
        const answer = await api.removePromo({ code: cart.code, store: storeCode });
        apply(cart.store, answer ?? (await api.getCart(cart.code, storeCode)));
      });
    },
    forget(storeCode) {
      const carts = without(storeCode);
      persist(carts);
      const pending = Object.fromEntries(
        Object.entries(state.pending).filter(([key]) => !key.startsWith(`${storeCode}|`)),
      );
      emit({ carts, pending });
    },
    reset() {
      persist([]);
      inFlight.clear();
      emit({ carts: [], pending: {}, error: null, ready: true });
    },
    syncAccount() {
      return enqueue(async () => {
        const result: AccountSyncResult = { merged: 0, reduced: [], added: 0 };
        if (!api.claimCart || !api.listAccountCarts) return result;
        const saved: SavedCart[] = state.carts.length
          ? state.carts.map(({ code, store }) => ({ code, store }))
          : readSaved();
        emit({ loading: true, error: null });
        try {
          for (const item of saved) {
            try {
              const claimed = await api.claimCart(item.code, item.store.code);
              if (claimed?.merged) result.merged += 1;
              result.reduced.push(...(claimed?.reduced || []));
              apply(item.store, claimed?.cart ?? null);
            } catch (error) {
              const status = errorStatus(error);
              // Gone, ordered, or another account's: this device forgets it.
              if (status === 404 || status === 409) apply(item.store, null);
              else throw error;
            }
          }
          for (const account of await api.listAccountCarts()) {
            const storeRef: CartStoreRef = {
              code: account.storeCode,
              name: account.storeName ?? null,
              slug: account.storeSlug ?? null,
              currency: account.currency ?? null,
            };
            const known = cartOf(account.storeCode);
            if (known?.code === account.code) continue;
            try {
              const before = !!known;
              apply(storeRef, await api.getCart(account.code, account.storeCode));
              if (!before && cartOf(account.storeCode)) result.added += 1;
            } catch (error) {
              if (errorStatus(error) !== 404) throw error;
            }
          }
          return result;
        } catch (error) {
          emit({ error: errorMessage(error, msg("Could not load your cart")) });
          throw error;
        } finally {
          emit({ loading: false, ready: true });
        }
      });
    },
    cartFor: cartOf,
    quantityOf(productId, storeCode) {
      const key = pendingKey(storeCode, productId);
      return state.pending[key] ?? serverQuantity(storeCode, String(productId));
    },
  };
  return engine;
}

function emptyStoreCart(saved: SavedCart): StoreCart {
  return {
    code: saved.code,
    store: saved.store,
    lines: [],
    subtotal: 0,
    displaySubtotal: null,
    total: 0,
    displayTotal: null,
    totals: [],
    promoCode: null,
    offer: null,
  };
}

/**
 * The goods in a store's cart before any offer: what the free delivery threshold and an offer's
 * minimum order are compared with (storefront plan §9.2), so an offer never removes free delivery.
 */
export function goodsTotal(cart: Pick<StoreCart, "lines">): number {
  return Math.round(cart.lines.reduce((sum, line) => sum + line.subTotal, 0) * 100) / 100;
}

/** A store cart's lines with the quantities still being saved; lines set to 0 drop out. */
export function storeCartLines(state: CartState, cart: StoreCart): CartLine[] {
  return cart.lines
    .map((line) => ({ ...line, quantity: state.pending[pendingKey(cart.store.code, line.id)] ?? line.quantity }))
    .filter((line) => line.quantity > 0);
}

/** The carts that still hold items, in order. */
export function filledCarts(state: CartState): StoreCart[] {
  return state.carts.filter((cart) => storeCartLines(state, cart).length > 0);
}

/** Number of items across every pharmacy's cart, counting the quantities still being saved. */
export function cartCount(state: CartState): number {
  const counted = new Set<string>();
  let total = 0;
  for (const cart of state.carts) {
    for (const line of cart.lines) {
      const key = pendingKey(cart.store.code, line.id);
      counted.add(key);
      total += state.pending[key] ?? line.quantity;
    }
  }
  for (const [key, quantity] of Object.entries(state.pending)) {
    if (!counted.has(key)) total += quantity;
  }
  return total;
}

/** What the customer pays across every pharmacy: the sum of the stores' backend totals. */
export function groupTotal(state: CartState): number {
  return filledCarts(state).reduce((sum, cart) => sum + num(cart.total), 0);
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
 * Every cart's items as the marketplace screens list them ({ id, qty, ... }), with the
 * quantities still being saved. Product ids come back as numbers where they are numeric.
 */
export function cartViewItems(state: CartState): CartViewItem[] {
  const toId = (key: string): string | number => (/^\d+$/.test(key) ? Number(key) : key);
  return state.carts.flatMap((cart) =>
    storeCartLines(state, cart).map((line) => ({
      id: toId(line.id),
      sku: line.sku,
      name: line.name,
      image: line.image,
      price: line.price,
      mrp: line.price,
      qty: line.quantity,
      isLive: true as const,
      storeCode: cart.store.code,
      storeName: cart.store.name ?? null,
    })),
  );
}

/**
 * An amount in the store's currency, e.g. ₹1,250.00. Rupees when the backend sent no currency, because
 * Lylac-One sells in India only; the plain number when the code is unknown.
 */
export function formatMoney(value: number | null | undefined, currency?: string | null): string {
  const amount = num(value);
  try {
    return new Intl.NumberFormat("en-IN", { style: "currency", currency: currency || "INR" }).format(amount);
  } catch {
    return amount.toFixed(2);
  }
}

const TOTAL_LABELS: Record<string, string> = {
  "order.total.subtotal": msg("Subtotal"),
  "order.total.shipping": msg("Delivery"),
  "order.total.handling": msg("Handling"),
  "order.total.tax": msg("Tax"),
  "order.total.discount": msg("Discount"),
  "order.total.total": msg("Total"),
};

/** The backend's order total lines, labelled for the customer, the grand total last. */
export function totalLines(
  state: Pick<StoreCart, "totals" | "subtotal" | "total">,
  currency?: string | null,
  t: Translate = english,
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
        (TOTAL_LABELS[code] && t(TOTAL_LABELS[code])) ||
        (line.title && !line.title.includes(".") ? line.title : null) ||
        code.replace(/^order\.total\./, "").replace(/^\w/, (c) => c.toUpperCase());
      // the offer's line: the code is its text and the amount a saving (storefront plan R3)
      if (code === "order.total.discount") {
        return {
          code,
          label: line.text ? t("Offer {code}", { code: line.text }) : label,
          amount: `−${formatMoney(Math.abs(Number(line.value) || 0), currency)}`,
          grand: false,
        };
      }
      return {
        code,
        label,
        amount: line.text || formatMoney(line.value, currency),
        grand: code === "order.total.total",
      };
    })
    .sort((a, b) => Number(a.grand) - Number(b.grand));
}
