// The shops a signed-out visitor used on this device (ADR 0025). Only the store code and a time are
// kept; names and logos are fetched when shown. It is never sent to an account.

export const GUEST_HISTORY_KEY = "lylac-shop-history";
export const GUEST_HISTORY_MAX = 20;
export const GUEST_HISTORY_DAYS = 90;
/** A product view within this time of the last interaction with the shop is not recorded. */
export const VIEW_COOLDOWN_MS = 5 * 60 * 1000;

export type InteractionType = "PRODUCT_VIEW" | "ADD_TO_CART" | "ORDER_PLACED";

export interface GuestEntry {
  /** Upper case. */
  storeCode: string;
  /** Epoch milliseconds. */
  lastInteractionAt: number;
}

const newestFirst = (a: GuestEntry, b: GuestEntry) => b.lastInteractionAt - a.lastInteractionAt;

/** The valid entries in a stored value: one per shop, not expired, newest first, at most the cap. */
export function parseGuestHistory(raw: string | null | undefined, now: number): GuestEntry[] {
  let value: unknown;
  try {
    value = JSON.parse(raw || "[]");
  } catch {
    return [];
  }
  if (!Array.isArray(value)) return [];
  const oldest = now - GUEST_HISTORY_DAYS * 24 * 60 * 60 * 1000;
  const byCode = new Map<string, number>();
  for (const item of value as Partial<GuestEntry>[]) {
    const { storeCode, lastInteractionAt: at } = item ?? {};
    if (typeof storeCode !== "string" || !storeCode || typeof at !== "number" || !Number.isFinite(at)) continue;
    const code = storeCode.toUpperCase();
    if (at >= oldest && at > (byCode.get(code) ?? -Infinity)) byCode.set(code, at);
  }
  return [...byCode]
    .map(([storeCode, lastInteractionAt]) => ({ storeCode, lastInteractionAt }))
    .sort(newestFirst)
    .slice(0, GUEST_HISTORY_MAX);
}

/** The list after an interaction, or null when it changes nothing. A time never moves back. */
export function applyInteraction(
  entries: GuestEntry[],
  storeCode: string,
  type: InteractionType,
  at: number,
): GuestEntry[] | null {
  const code = storeCode.toUpperCase();
  const existing = entries.find((entry) => entry.storeCode === code);
  const notAfter = type === "PRODUCT_VIEW" ? at - VIEW_COOLDOWN_MS : at;
  if (existing && existing.lastInteractionAt > notAfter) return null;
  return [{ storeCode: code, lastInteractionAt: at }, ...entries.filter((entry) => entry !== existing)]
    .sort(newestFirst)
    .slice(0, GUEST_HISTORY_MAX);
}

const listeners = new Set<() => void>();

/** The stored value as it is, "" when there is none. A string, so snapshots compare by value. */
export function getSnapshot(): string {
  try {
    return window.localStorage.getItem(GUEST_HISTORY_KEY) ?? "";
  } catch {
    return "";
  }
}

/** Null means the page has not read storage yet. */
export function getServerSnapshot(): null {
  return null;
}

/** Calls the listener after every change, made in this tab or another. Returns the unsubscribe. */
export function subscribe(listener: () => void): () => void {
  // The storage event fires only in other tabs; `save` covers this one.
  const onStorage = (event: StorageEvent) => {
    if (event.key === GUEST_HISTORY_KEY || event.key === null) listener();
  };
  listeners.add(listener);
  window.addEventListener("storage", onStorage);
  return () => {
    listeners.delete(listener);
    window.removeEventListener("storage", onStorage);
  };
}

/** The only writer. It never throws: history must not break what the visitor is doing. */
function save(entries: GuestEntry[]): void {
  try {
    if (entries.length) window.localStorage.setItem(GUEST_HISTORY_KEY, JSON.stringify(entries));
    else window.localStorage.removeItem(GUEST_HISTORY_KEY);
  } catch {
    return; // Storage full or unavailable: nothing changed.
  }
  listeners.forEach((listener) => {
    try {
      listener();
    } catch {
      // One failing listener must not stop the others.
    }
  });
}

export function record(storeCode: string, type: InteractionType, at: number = Date.now()): void {
  if (!storeCode) return;
  const next = applyInteraction(parseGuestHistory(getSnapshot(), at), storeCode, type, at);
  if (next) save(next);
}

/** Removes a shop unless it was used after `at`, so a use during a request is never lost. */
export function removeIfNotNewer(storeCode: string, at: number): void {
  const code = storeCode.toUpperCase();
  const entries = parseGuestHistory(getSnapshot(), Date.now());
  const next = entries.filter((entry) => entry.storeCode !== code || entry.lastInteractionAt > at);
  if (next.length < entries.length) save(next);
}

export function clear(): void {
  if (getSnapshot()) save([]);
}
