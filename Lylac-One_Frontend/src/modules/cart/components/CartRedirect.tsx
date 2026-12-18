"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";

// The cart and checkout have their own pages, /cart and /checkout (plan module 6.4). The old
// /?view=cart and /?view=checkout screens send the shopper there.
export function CartRedirect({ to }: { to: "cart" | "checkout" }) {
  const router = useRouter();
  useEffect(() => {
    router.replace(`/${to}`);
  }, [router, to]);
  return (
    <div className="container py-16 text-center" role="status" aria-live="polite">
      <div className="w-8 h-8 mx-auto border-2 border-primary border-t-transparent rounded-full animate-spin" />
    </div>
  );
}
