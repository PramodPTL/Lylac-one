import { API_BASE } from "@/lib/api";

// Storefront counters (storefront plan R6, §16.3, ADR 0048). Only an event name and what it was
// about are sent: no customer, session, address or device, and nothing is stored in the browser.
// Events wait up to a few seconds and go in batches of at most 20; a failed send is dropped and
// never affects the page. Nothing is sent while the analytics switch is off.

export type StorefrontEventName =
  | "SECTION_SEEN"
  | "BANNER_CLICK"
  | "PRODUCT_VIEW"
  | "ADD_TO_CART"
  | "SEARCH"
  | "SEARCH_NO_RESULT"
  | "OFFER_COPIED"
  | "OFFER_APPLIED"
  | "CHECKOUT_STARTED";

type QueuedEvent = { event: StorefrontEventName; target?: string };

export const BATCH = 20;
export const WAIT_MS = 4000;

/** null until the server has answered: events then wait, and go only if the switch is on. */
let enabled: boolean | null = null;
const queues = new Map<string, QueuedEvent[]>();
const waiting: { store: string; item: QueuedEvent }[] = [];
const WAITING_MAX = 50;
let timer: ReturnType<typeof setTimeout> | null = null;
let listening = false;

/** Turns sending on or off, from the server's features answer. Turning it off drops what waits. */
export function setAnalyticsEnabled(on: boolean) {
  enabled = on;
  const early = waiting.splice(0, waiting.length);
  if (!on) {
    queues.clear();
  } else {
    // what happened before the server answered, such as the product view on the first page
    early.forEach(({ store, item }) => track(store, item.event, item.target));
  }
  if (on && !listening && typeof document !== "undefined") {
    listening = true;
    document.addEventListener("visibilitychange", () => {
      if (document.visibilityState === "hidden") flushEvents();
    });
  }
}

export function analyticsEnabled(): boolean {
  return enabled === true;
}

/** Counts one event for a store; what it is about is a section key, a product id, search words or an offer code. */
export function track(store: string | null | undefined, event: StorefrontEventName, target?: string | number | null) {
  if (enabled === false || !store || typeof window === "undefined") return;
  const item: QueuedEvent = target === undefined || target === null || target === "" ? { event } : { event, target: String(target) };
  if (enabled === null) {
    if (waiting.length < WAITING_MAX) waiting.push({ store, item });
    return;
  }
  const queue = queues.get(store) ?? [];
  queue.push(item);
  queues.set(store, queue);
  if (queue.length >= BATCH) {
    flushEvents();
    return;
  }
  if (!timer) timer = setTimeout(flushEvents, WAIT_MS);
}

/** Sends what waits, one request per store and per 20 events. */
export function flushEvents() {
  if (timer) {
    clearTimeout(timer);
    timer = null;
  }
  if (!enabled) return;
  for (const [store, queue] of queues) {
    queues.delete(store);
    for (let i = 0; i < queue.length; i += BATCH) {
      send(store, queue.slice(i, i + BATCH));
    }
  }
}

function send(store: string, events: QueuedEvent[]) {
  try {
    void fetch(`${API_BASE.replace(/\/$/, "")}/api/v1/store/events?store=${encodeURIComponent(store)}`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ events }),
      keepalive: true,
      credentials: "omit",
    }).catch(() => undefined);
  } catch {
    // counting never gets in the shopper's way
  }
}

/** For tests: forget everything. */
export function resetAnalytics() {
  enabled = null;
  queues.clear();
  waiting.length = 0;
  if (timer) clearTimeout(timer);
  timer = null;
}
