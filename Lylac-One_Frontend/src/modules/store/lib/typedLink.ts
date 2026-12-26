// Typed links (storefront plan §7.4, P12): a banner or button names what it leads to, never a
// free web address, so a pharmacy's customer is not sent elsewhere.
import { API_BASE } from "@/lib/api";
import { storePaths } from "@/lib/storeSlug";

export type TypedLink =
  | { type: "PRODUCT" | "CATEGORY" | "BRAND" | "ARTICLE"; id: number }
  | { type: "SEARCH"; term: string }
  | { type: "OFFERS" | "ABOUT" | "CALL" | "WHATSAPP" };

export interface LinkTarget {
  href: string;
  /** Opens outside the storefront (a call or WhatsApp). */
  external: boolean;
}

/** A link from section settings, or null when it is missing or not one of the known types. */
export function parseTypedLink(value: unknown): TypedLink | null {
  if (!value || typeof value !== "object") return null;
  const link = value as Record<string, unknown>;
  const id = typeof link.id === "number" && Number.isInteger(link.id) && link.id > 0 ? link.id : null;
  switch (link.type) {
    case "PRODUCT":
    case "CATEGORY":
    case "BRAND":
    case "ARTICLE":
      return id === null ? null : { type: link.type, id };
    case "SEARCH":
      return typeof link.term === "string" && link.term.trim() ? { type: "SEARCH", term: link.term.trim() } : null;
    case "OFFERS":
    case "ABOUT":
    case "CALL":
    case "WHATSAPP":
      return { type: link.type };
    default:
      return null;
  }
}

/**
 * A greeting naming the store, the only text added to a WhatsApp link. No medicine names are
 * added by us (storefront plan §4.2).
 */
export function whatsappHref(number: string, storeName: string, text?: string): string {
  const digits = number.replace(/\D/g, "");
  const message = text ?? `Hello ${storeName}, I would like to place an order.`;
  return `https://wa.me/${digits}?text=${encodeURIComponent(message)}`;
}

/** Where a typed link leads, or null when the store lacks what it needs (no phone, for example). */
export function linkTarget(
  link: TypedLink | null,
  store: { slug: string; name: string },
  contact: { phone?: string | null; whatsapp?: string | null },
): LinkTarget | null {
  if (!link) return null;
  switch (link.type) {
    case "PRODUCT":
      return { href: storePaths.product(store.slug, `product-${link.id}`), external: false };
    case "CATEGORY":
      return { href: storePaths.category(store.slug, link.id), external: false };
    case "BRAND":
      return { href: `${storePaths.search(store.slug)}?brand=${link.id}`, external: false };
    case "SEARCH":
      return { href: storePaths.search(store.slug, link.term), external: false };
    case "ABOUT":
      return { href: storePaths.about(store.slug), external: false };
    case "OFFERS":
      return { href: storePaths.section(store.slug, "offers"), external: false };
    case "ARTICLE":
      // Lylac-One's health library (R5); /health finds the article's address from its id
      return { href: `/health?article=${link.id}`, external: false };
    case "CALL":
      return contact.phone ? { href: `tel:${contact.phone.replace(/[^\d+]/g, "")}`, external: true } : null;
    case "WHATSAPP":
      return contact.whatsapp ? { href: whatsappHref(contact.whatsapp, store.name), external: true } : null;
  }
}

/** A picture saved as a path on the API host gets the host; a full address is kept. */
export function assetUrl(path: string | null | undefined): string | null {
  if (!path) return null;
  if (/^https?:\/\//i.test(path)) return path;
  return path.startsWith("/") ? `${API_BASE.replace(/\/$/, "")}${path}` : null;
}
