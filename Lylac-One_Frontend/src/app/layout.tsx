import type { ReactNode } from "react";
import '../styles/globals.css';

import { Toaster } from "@/components/ui/sonner";
import { Providers } from "@/providers/Providers";
import { connection } from "next/server";

export const metadata = {
  title: "Lylac One — Your Neighbourhood Pharmacy, Delivered",
  description:
    "Order medicines from nearby pharmacies. Fast delivery, verified stores, and trusted healthcare — all in one app.",
};

export default async function RootLayout({ children }: { children: ReactNode }) {
  // Render per request so Next.js can put the Content Security Policy nonce from
  // src/proxy.ts on its inline scripts (plan module 1.4); a prebuilt page has no nonce.
  await connection();
  return (
    <html lang="en">
      <body className="min-h-screen bg-background antialiased">
        <Providers>
          {children}
          <Toaster position="top-center" richColors />
        </Providers>
      </body>
    </html>
  );
}
