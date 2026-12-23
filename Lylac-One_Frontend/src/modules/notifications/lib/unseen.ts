// Which order updates are new on this device (customer frontend 5.2, D10: derived, nothing stored
// on the server). The newest update id seen is kept on the device; it is removed at sign-out like
// every lylac-* key, so after signing in again the recent updates show as new once more.

export const SEEN_KEY = "lylac-order-updates-seen";

/** The newest id seen, or 0. */
export function readSeen(raw: string | null | undefined): number {
  const n = Number(raw);
  return Number.isFinite(n) && n > 0 ? n : 0;
}

/** How many of these updates are newer than the newest one seen. */
export function unseenCount(events: { id: number }[], seen: number): number {
  return events.filter((event) => event.id > seen).length;
}

/** The id to remember after showing these updates: never lower than the one already kept. */
export function nextSeen(events: { id: number }[], seen: number): number {
  return events.reduce((max, event) => Math.max(max, event.id), seen);
}
