import type { ReactNode } from "react";
import '../styles/globals.css';

import { Toaster } from "@/components/ui/sonner";
import { Providers } from "@/providers/Providers";
import { connection } from "next/server";
import { LanguageProvider } from "@/i18n/LanguageProvider";
import { getT, loadLanguage } from "@/i18n/server";

export async function generateMetadata() {
  const t = await getT();
  return {
    title: t("Lylac-One — Your Neighbourhood Pharmacy, Delivered"),
    description: t("Order medicines online from your local pharmacy."),
  };
}

export default async function RootLayout({ children }: { children: ReactNode }) {
  // Render per request so Next.js can put the Content Security Policy nonce from
  // src/proxy.ts on its inline scripts (plan module 1.4); a prebuilt page has no nonce.
  await connection();
  // The shopper's language, from the cookie the language menu sets; English without one.
  const { language, messages } = await loadLanguage();
  return (
    <html lang={language}>
      <body className="min-h-screen bg-background antialiased">
        <LanguageProvider language={language} messages={messages}>
          <Providers>
            {children}
            <Toaster position="top-center" richColors />
          </Providers>
        </LanguageProvider>
      </body>
    </html>
  );
}
