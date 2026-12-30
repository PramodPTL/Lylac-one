"use client";

import Link from "next/link";
import { useT } from "@/i18n/LanguageProvider";
import { useStorefrontFeatures } from "@/modules/offers/hooks/useOffers";
import { menuGroups, stripLinks } from "../lib/siteMenu";
import { MenuDropdown } from "./MenuDropdown";

/**
 * The thin strip above the top bar: "For pharmacies" and "Help", on every screen size. The shopping
 * screens' top bar is full, so there the grouped menus sit in this strip too (`menus`, from tablet
 * width up); the brand pages show them in their own header.
 */
export function SiteStrip({ menus = false }: { menus?: boolean }) {
  const t = useT();
  const { articles } = useStorefrontFeatures();
  const links = stripLinks();
  const groups = menus ? menuGroups({ articles }) : [];
  if (links.length === 0 && groups.length === 0) return null;
  return (
    <div className={`relative z-50 border-b border-border bg-background ${links.length === 0 ? "hidden md:block" : ""}`}>
      <nav aria-label="Lylac-One" className="container flex min-h-10 items-center gap-1">
        <div className="hidden items-center gap-1 md:flex">
          {groups.map((group) => <MenuDropdown key={group.id} group={group} />)}
        </div>
        <div className="ml-auto flex items-center gap-1">
          {links.map((link) => (
            <Link key={link.href} href={link.href} className="rounded-full px-3 py-1.5 text-sm font-medium hover:bg-muted">
              {t(link.label)}
            </Link>
          ))}
        </div>
      </nav>
    </div>
  );
}
