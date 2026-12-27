import Link from "next/link";
import type { ReactNode } from "react";
import { type Translate } from "@/i18n/translate";

/** The plain frame of Lylac-One's health pages: a way back to the marketplace and the advice note. */
export function HealthChrome({ children, t }: { children: ReactNode; t: Translate }) {
  return (
    <>
      <header className="border-b bg-background">
        <div className="container flex h-14 items-center justify-between gap-4">
          <Link href="/" className="font-extrabold tracking-tight">Lylac-One</Link>
          <Link href="/health" className="text-sm font-semibold hover:underline">{t("Health articles")}</Link>
        </div>
      </header>
      <main id="main" className="container max-w-3xl py-8">{children}</main>
      <footer className="border-t">
        <p className="container max-w-3xl py-6 text-xs text-muted-foreground">
          {t("These articles give general information and do not replace advice from a doctor or pharmacist who knows your health. In an emergency, call 112.")}
        </p>
      </footer>
    </>
  );
}
