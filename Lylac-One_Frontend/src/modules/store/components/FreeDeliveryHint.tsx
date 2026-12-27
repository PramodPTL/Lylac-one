import { Truck } from "lucide-react";
import { formatMoney } from "@/modules/cart/lib/cartEngine";
import { useT } from "@/i18n/LanguageProvider";

/** A pharmacy's own free delivery threshold (its delivery settings). */
export interface FreeDeliveryRule {
  storeCode: string;
  above: number;
}

/** How much more makes delivery free, or null when it is already free or no rule applies. */
export function amountToFreeDelivery(rule: FreeDeliveryRule | undefined, subtotal: number): number | null {
  if (!rule || !(rule.above > 0)) return null;
  const left = Math.round((rule.above - subtotal) * 100) / 100;
  return left > 0 ? left : null;
}

/** "Add ₹120 more for free delivery" from the store's own setting (storefront plan §8.7). */
export function FreeDeliveryHint({ rule, subtotal, currency }: { rule: FreeDeliveryRule; subtotal: number; currency?: string | null }) {
  const t = useT();
  const left = amountToFreeDelivery(rule, subtotal);
  return (
    <p className="flex items-center gap-2 rounded-xl bg-muted px-3 py-2 text-sm">
      <Truck className="w-4 h-4 shrink-0" aria-hidden />
      {left === null ? t("Delivery is free for this order.") : t("Add {amount} more for free delivery.", { amount: formatMoney(left, currency || "INR") })}
    </p>
  );
}
