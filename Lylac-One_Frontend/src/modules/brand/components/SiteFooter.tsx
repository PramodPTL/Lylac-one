"use client";

import Link from "next/link";
import { useT } from "@/i18n/LanguageProvider";
import { useStorefrontFeatures } from "@/modules/offers/hooks/useOffers";
import { company, contactHref } from "../content/company";
import { footerGroups } from "../lib/siteMenu";
import { BrandLogo } from "./BrandLogo";
import { CompanyFactText } from "./CompanyFactText";

/**
 * Lylac-One's footer, on the shopping screens and the brand pages. A pharmacy's own pages keep the
 * pharmacy's footer. `aboveBottomBar` leaves room for the phone bottom bar of the shopping screens.
 */
export function SiteFooter({ aboveBottomBar = false }: { aboveBottomBar?: boolean }) {
  const t = useT();
  const { articles } = useStorefrontFeatures();
  return (
    <footer className={`mt-8 border-t border-border bg-muted/30 md:mt-16 ${aboveBottomBar ? "pb-20 md:pb-0" : ""}`}>
      <div className="container grid gap-8 py-10 md:py-12 lg:grid-cols-[minmax(0,1fr)_minmax(0,2fr)]">
        <div className="space-y-3">
          <BrandLogo small />
          <p className="max-w-sm text-sm text-muted-foreground">{t("Order from your neighbourhood pharmacy online.")}</p>
          <address className="space-y-1 text-sm not-italic text-muted-foreground">
            <p><CompanyFactText fact={company.legalName} /></p>
            <p><CompanyFactText fact={company.address} /></p>
            <p>{t("Phone")}: <CompanyFactText fact={company.phone} href={contactHref("phone")} /></p>
            <p>{t("Email")}: <CompanyFactText fact={company.email} href={contactHref("email")} /></p>
          </address>
        </div>
        <nav aria-label={t("More from Lylac-One")} className="grid grid-cols-2 gap-8 sm:grid-cols-4">
          {footerGroups({ articles }).map((group) => (
            <div key={group.id}>
              <h2 className="text-sm font-semibold">{t(group.label)}</h2>
              <ul className="mt-2">
                {group.links.map((link) => (
                  <li key={link.href}>
                    <Link href={link.href} className="inline-block py-1.5 text-sm text-muted-foreground hover:text-foreground hover:underline">
                      {t(link.label)}
                    </Link>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </nav>
      </div>
      <div className="border-t border-border px-4 py-4 text-center text-xs text-muted-foreground">
        {t("© 2026 Lylac-One. All rights reserved.")}
      </div>
    </footer>
  );
}
