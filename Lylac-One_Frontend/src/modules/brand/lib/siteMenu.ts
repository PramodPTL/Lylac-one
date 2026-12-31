// The grouped menus and the footer's link columns (brand site plan, "Menus and footer"). A link
// whose page is not built yet is left out, and so is a group with no links.
import { msg } from "@/i18n/translate";
import { BRAND_PAGES, brandPath, type BrandPage } from "./brandPaths";
import { helpHref } from "./helpPaths";

export type MenuLink = { label: string; href: string };
export type MenuGroup = { id: string; label: string; links: MenuLink[] };
export type MenuOptions = {
  /** Health articles are switched on (ADR 0044). */
  articles?: boolean;
  pages?: typeof BRAND_PAGES;
};

type Candidate = { label: string; href: string | null };

const group = (id: string, label: string, links: Candidate[]): MenuGroup => ({
  id,
  label,
  links: links.filter((link): link is MenuLink => link.href !== null),
});

const withLinks = (groups: MenuGroup[]) => groups.filter((entry) => entry.links.length > 0);

/** "For pharmacies" and "Help", at the very top of every Lylac-One page. */
export function stripLinks({ pages = BRAND_PAGES }: MenuOptions = {}): MenuLink[] {
  const path = (page: BrandPage) => brandPath(page, pages);
  return group("strip", "", [
    { label: msg("For pharmacies"), href: path("forPharmacies") },
    { label: msg("Help"), href: path("help") },
  ]).links;
}

export function menuGroups({ articles = false, pages = BRAND_PAGES }: MenuOptions = {}): MenuGroup[] {
  const path = (page: BrandPage) => brandPath(page, pages);
  return withLinks([
    group("shop", msg("Shop"), [
      { label: msg("Medicines"), href: path("medicines") ?? "/?view=search" },
      { label: msg("Categories"), href: path("categories") ?? "/?view=categories" },
      { label: msg("Health articles"), href: articles ? "/health" : null },
    ]),
    group("pharmacies", msg("Pharmacies"), [
      { label: msg("Pharmacies near me"), href: "/?view=all-pharmacies" },
      { label: msg("Recently visited shops"), href: "/?view=recent-shops" },
      { label: msg("Pharmacies by city"), href: path("pharmacies") },
    ]),
    group("help", msg("Help"), [
      { label: msg("Help centre"), href: path("help") },
      { label: msg("How it works"), href: path("howItWorks") },
      { label: msg("Contact"), href: path("contact") },
      { label: msg("Check a ticket"), href: path("help") && "/contact#status" },
    ]),
  ]);
}

export function footerGroups({ articles = false, pages = BRAND_PAGES }: MenuOptions = {}): MenuGroup[] {
  const path = (page: BrandPage) => brandPath(page, pages);
  return withLinks([
    group("customers", msg("Customers"), [
      // the list near the shopper holds every pharmacy; /pharmacies only those that agreed to be listed
      { label: msg("Find a pharmacy"), href: "/?view=all-pharmacies" },
      { label: msg("Orders"), href: "/account/orders" },
      { label: msg("Wishlist"), href: "/account/wishlist" },
      { label: msg("How it works"), href: path("howItWorks") },
      { label: msg("Health articles"), href: articles ? "/health" : null },
    ]),
    group("pharmacies", msg("Pharmacies"), [
      { label: msg("Why Lylac-One"), href: path("forPharmacies") },
      { label: msg("Request a demo"), href: path("demo") },
      { label: msg("Pricing"), href: path("pricing") },
      { label: msg("What's new"), href: path("updates") },
      { label: msg("Help for owners"), href: path("help") && helpHref("running-your-store") },
    ]),
    group("company", msg("Company"), [
      { label: msg("About"), href: path("about") },
      { label: msg("Trust and safety"), href: path("trust") },
      { label: msg("Contact"), href: path("contact") },
    ]),
    group("legal", msg("Legal"), [
      { label: msg("Privacy"), href: path("privacy") },
      { label: msg("Terms"), href: path("terms") },
      { label: msg("Refunds"), href: path("refunds") },
      { label: msg("Delivery"), href: path("delivery") },
      { label: msg("Grievance"), href: path("grievance") },
    ]),
  ]);
}
