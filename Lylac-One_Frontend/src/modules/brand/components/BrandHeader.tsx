"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { Menu, Moon, ShoppingCart, Sun, User } from "lucide-react";
import { useState } from "react";
import { Sheet, SheetContent, SheetTitle, SheetTrigger } from "@/components/ui/sheet";
import { readShownTheme, useColourTheme } from "@/shared/theme/useColourTheme";
import { themeById } from "@/shared/theme/themes";
import { LanguageSelect } from "@/i18n/LanguageSelect";
import { useT } from "@/i18n/LanguageProvider";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { useCart } from "@/modules/cart/hooks/useCart";
import { cartCount as countItems } from "@/modules/cart/lib/cartEngine";
import { useStorefrontFeatures } from "@/modules/offers/hooks/useOffers";
import { menuGroups } from "../lib/siteMenu";
import { BrandLogo } from "./BrandLogo";
import { MenuDropdown } from "./MenuDropdown";

/** The top bar of Lylac-One's own pages: grouped menus, or a drawer on a phone, and the same cart and account. */
export function BrandHeader() {
  const t = useT();
  const pathname = usePathname();
  const cartCount = countItems(useCart());
  const { isAuthed } = useAuth();
  const { articles } = useStorefrontFeatures();
  const [theme, setTheme] = useColourTheme();
  const dark = theme !== "system" && themeById(theme).dark;
  const [drawerOpen, setDrawerOpen] = useState(false);
  const groups = menuGroups({ articles });
  const iconButton = "relative rounded-full p-2.5 hover:bg-muted";

  return (
    <header className="sticky top-0 z-40 border-b border-border bg-background">
      <div className="container flex h-16 items-center gap-1 sm:gap-2">
        <Sheet open={drawerOpen} onOpenChange={setDrawerOpen}>
          <SheetTrigger aria-label={t("Menu")} className={`${iconButton} -ml-2 md:hidden`}>
            <Menu className="h-5 w-5" aria-hidden />
          </SheetTrigger>
          <SheetContent side="left" className="overflow-y-auto" aria-describedby={undefined}>
            <SheetTitle>{t("Menu")}</SheetTitle>
            <nav aria-label={t("Menu")} className="mt-4 space-y-5">
              {groups.map((group) => (
                <div key={group.id}>
                  <h2 className="text-sm font-semibold text-muted-foreground">{t(group.label)}</h2>
                  <ul className="mt-1">
                    {group.links.map((link) => (
                      <li key={link.href}>
                        <Link href={link.href} onClick={() => setDrawerOpen(false)} className="block py-2.5 font-medium hover:underline">
                          {t(link.label)}
                        </Link>
                      </li>
                    ))}
                  </ul>
                </div>
              ))}
            </nav>
          </SheetContent>
        </Sheet>

        <Link href="/" aria-label={t("Lylac-One home")} className="shrink-0"><BrandLogo /></Link>

        <nav aria-label={t("Menu")} className="ml-4 hidden items-center gap-1 md:flex">
          {groups.map((group) => <MenuDropdown key={group.id} group={group} />)}
        </nav>

        <div className="ml-auto flex items-center">
          <LanguageSelect compact />
          <button
            type="button"
            onClick={() => setTheme(themeById(readShownTheme()).dark ? "light" : "midnight")}
            aria-label={t("Toggle theme")}
            className={`${iconButton} hidden sm:block`}
          >
            {dark ? <Sun className="h-5 w-5" aria-hidden /> : <Moon className="h-5 w-5" aria-hidden />}
          </button>
          <Link
            href="/cart"
            aria-label={cartCount > 0 ? t(cartCount === 1 ? "Cart, {cartCount} item" : "Cart, {cartCount} items", { cartCount }) : t("Cart")}
            className={iconButton}
          >
            <ShoppingCart className="h-5 w-5" aria-hidden />
            {cartCount > 0 && (
              <span aria-hidden className="absolute right-0 top-0 min-w-5 rounded-full bg-primary px-1 text-center text-xs font-semibold leading-5 text-primary-foreground">
                {cartCount}
              </span>
            )}
          </Link>
          {isAuthed ? (
            <Link href="/account" aria-label={t("Account")} className={iconButton}>
              <User className="h-5 w-5" aria-hidden />
            </Link>
          ) : (
            <Link
              href={`/?view=auth&next=${encodeURIComponent(pathname || "/")}`}
              className="ml-1 rounded-full bg-primary px-3 py-2 sm:px-4 text-sm font-medium text-primary-foreground hover:bg-primary/90"
            >
              {t("Login")}
            </Link>
          )}
        </div>
      </div>
    </header>
  );
}
