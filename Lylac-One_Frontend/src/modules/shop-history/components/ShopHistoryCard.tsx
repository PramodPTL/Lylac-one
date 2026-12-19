"use client";

import { Badge } from "@/components/ui/badge";
import { SmartImage } from "@/shared/components/SmartImage";
import type { RecentShop } from "../hooks/useRecentShops";

const visited = (at: RecentShop["lastInteractionAt"]) =>
  new Date(at).toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" });

/** One recently visited shop. An unavailable shop is shown but cannot be opened. */
export function ShopHistoryCard({ shop, onOpenStore }: { shop: RecentShop; onOpenStore: (slug: string) => void }) {
  const name = shop.storeName || "Pharmacy";
  const open = shop.status !== "UNAVAILABLE" && shop.slug ? shop.slug : null;
  return (
    <button
      type="button"
      disabled={!open}
      onClick={() => open && onOpenStore(open)}
      className="flex w-full items-center gap-3 rounded-2xl border border-border bg-card p-3 text-left enabled:hover:shadow-card disabled:opacity-60"
    >
      <span className="relative flex h-12 w-12 shrink-0 items-center justify-center overflow-hidden rounded-xl bg-accent text-lg font-bold text-primary">
        {shop.logo ? (
          <SmartImage src={shop.logo} alt="" sizes="48px" className="object-contain" />
        ) : (
          name.charAt(0).toUpperCase()
        )}
      </span>
      <span className="min-w-0">
        <span className="block truncate font-semibold">{name}</span>
        <span className="block text-xs text-muted-foreground">Last visited {visited(shop.lastInteractionAt)}</span>
        {shop.status === "NOT_ACCEPTING_ORDERS" && <Badge variant="secondary">Not accepting orders</Badge>}
        {shop.status === "UNAVAILABLE" && <Badge variant="secondary">Unavailable</Badge>}
      </span>
    </button>
  );
}
