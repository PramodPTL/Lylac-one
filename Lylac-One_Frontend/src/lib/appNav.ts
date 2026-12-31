// Every screen of the marketplace app has its own address (plan module 7.3), so the
// browser's Back button, a refresh and a shared link all land on the same screen.

export type AppNavExtras = { store?: string | null; from?: string | null };

// Screens with an address of their own (brand site plan, modules 6.4 and 6.5).
const SCREEN_PATHS: Readonly<Record<string, string>> = {
  categories: "/categories",
  profile: "/account",
  orders: "/account/orders",
  wishlist: "/account/wishlist",
  settings: "/account/settings",
};
/** The screens opened as "profile-sub" that have one: /account/<name>. */
const ACCOUNT_SCREENS: ReadonlySet<string> = new Set(["addresses", "notifications", "pharmacies"]);
const ORDER_NUMBER = /^\d{1,18}$/;

function screenPath(view: string, id: string): string | null {
  if (view === "tracking") return ORDER_NUMBER.test(id) ? `${SCREEN_PATHS.orders}/${id}` : null;
  if (view === "profile-sub") return ACCOUNT_SCREENS.has(id) ? `${SCREEN_PATHS.profile}/${id}` : null;
  return Object.hasOwn(SCREEN_PATHS, view) ? SCREEN_PATHS[view] : null;
}

/** The screen at an address of its own, or null when there is none there. */
export function screenFromPath(pathname: string): { view: string; id: string | null } | null {
  const view = Object.keys(SCREEN_PATHS).find((name) => SCREEN_PATHS[name] === pathname);
  if (view) return { view, id: null };
  const [, section, name = "", id = "", ...rest] = pathname.split("/");
  if (section !== "account" || rest.length > 0) return null;
  if (name === "orders" && ORDER_NUMBER.test(id)) return { view: "tracking", id };
  return !id && ACCOUNT_SCREENS.has(name) ? { view: "profile-sub", id: name } : null;
}

/** Where an old /?view= address leads now, with its filters; null when it still is the address. */
export function movedScreenUrl(params: URLSearchParams): string | null {
  const path = screenPath(params.get("view") ?? "", params.get("id") ?? "");
  if (!path) return null;
  const rest = new URLSearchParams(params);
  rest.delete("view");
  rest.delete("id");
  const query = rest.toString();
  return query ? `${path}?${query}` : path;
}

/** The address of a marketplace screen, e.g. `/account/orders` or `/?view=medicine&id=42`. Home is `/`. */
export function appViewUrl(view: string, param?: string | number | null, extras: AppNavExtras = {}): string {
  if (!view || view === "home") return "/";
  const query = new URLSearchParams({ view });
  if (param !== undefined && param !== null && param !== "") query.set("id", String(param));
  if (extras.store) query.set("store", extras.store);
  if (extras.from) query.set("from", extras.from);
  return movedScreenUrl(query) ?? `/?${query.toString()}`;
}

/** The screen a /?view= address shows; anything unknown or missing is home. */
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

/** The screen of any address the marketplace app is drawn at. */
export function screenFromAddress(pathname: string | null, params: { get(name: string): string | null }) {
  return { ...viewFromParams(params), ...(pathname ? screenFromPath(pathname) : null) };
}

/** Opens a marketplace screen, e.g. `navigate("medicine", 42)`; "store" opens a pharmacy's page. */
export type Navigate = (view: string, param?: string | number | null, extras?: AppNavExtras) => void;
