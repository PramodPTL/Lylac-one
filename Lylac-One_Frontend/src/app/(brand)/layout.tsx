import type { ReactNode } from "react";
import { getT } from "@/i18n/server";
import { BrandHeader } from "@/modules/brand/components/BrandHeader";
import { SiteFooter } from "@/modules/brand/components/SiteFooter";
import { SiteStrip } from "@/modules/brand/components/SiteStrip";

// The frame of Lylac-One's own pages (brand site plan, ADR 0055). Nested under the one root layout,
// so moving between these pages, the shopping screens and a store keeps the cart and the session.
export default async function BrandLayout({ children }: { children: ReactNode }) {
  const t = await getT();
  return (
    <div className="flex min-h-screen flex-col bg-background">
      <a
        href="#main"
        className="sr-only focus:not-sr-only focus:absolute focus:left-4 focus:top-2 focus:z-60 focus:rounded-lg focus:bg-primary focus:px-4 focus:py-2 focus:text-primary-foreground"
      >
        {t("Skip to content")}
      </a>
      <SiteStrip />
      <BrandHeader />
      <main id="main" tabIndex={-1} className="flex-1 outline-hidden">{children}</main>
      <SiteFooter />
    </div>
  );
}
