// Every screen of the marketplace app has its own address (plan module 7.3), so the
// browser's Back button, a refresh and a shared link all land on the same screen.

export type AppNavExtras = { store?: string | null; from?: string | null };

/** The address of a marketplace screen, e.g. `/?view=medicine&id=42`. Home is `/`. */
export function appViewUrl(view: string, param?: string | number | null, extras: AppNavExtras = {}): string {
  if (!view || view === "home") return "/";
  const query = new URLSearchParams({ view });
  if (param !== undefined && param !== null && param !== "") query.set("id", String(param));
  if (extras.store) query.set("store", extras.store);
  if (extras.from) query.set("from", extras.from);
  return `/?${query.toString()}`;
}

/** The screen an address shows; anything unknown or missing is home. */
export function viewFromParams(params: { get(name: string): string | null }): {
  view: string;
  id: string | null;
  store: string | null;
  from: string | null;
} {
  return {
    view: params.get("view") || "home",
    id: params.get("id"),
    store: params.get("store"),
    from: params.get("from"),
  };
}

/** Opens a marketplace screen, e.g. `navigate("medicine", 42)`; "store" opens a pharmacy's page. */
export type Navigate = (view: string, param?: string | number | null, extras?: AppNavExtras) => void;
