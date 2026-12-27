"use client";

import Link from "next/link";
import type { ReactNode } from "react";
import { useT } from "@/i18n/LanguageProvider";

// A plain header for the shared cart and checkout outside a store's pages.
export function CartPageFrame({ children }: { children: ReactNode }) {
  const t = useT();
  return (
    <>
      <header className="border-b border-border bg-background">
        <div className="container flex items-center justify-between py-3">
          <Link href="/" className="text-xl font-bold text-primary tracking-tight">
            Lylac One
          </Link>
          <Link href="/" className="text-sm text-muted-foreground hover:text-foreground">
            {t("Continue shopping")}
          </Link>
        </div>
      </header>
      {children}
    </>
  );
}
