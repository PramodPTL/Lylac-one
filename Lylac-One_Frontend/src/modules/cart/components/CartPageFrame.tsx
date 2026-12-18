import Link from "next/link";
import type { ReactNode } from "react";

// A plain header for the shared cart and checkout outside a store's pages.
export function CartPageFrame({ children }: { children: ReactNode }) {
  return (
    <>
      <header className="border-b border-border bg-background">
        <div className="container flex items-center justify-between py-3">
          <Link href="/" className="text-xl font-bold text-primary tracking-tight">
            Lylac One
          </Link>
          <Link href="/" className="text-sm text-muted-foreground hover:text-foreground">
            Continue shopping
          </Link>
        </div>
      </header>
      {children}
    </>
  );
}
