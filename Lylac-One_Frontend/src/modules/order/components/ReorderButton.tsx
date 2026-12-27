"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { RotateCcw } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Sheet, SheetContent, SheetHeader, SheetTitle } from "@/components/ui/sheet";
import { cart } from "@/modules/cart/hooks/useCart";
import { listProducts } from "@/modules/medicine/services/medicine.service";
import {
  addableLines,
  planReorder,
  reorder,
  type ReorderCheckLine,
  type ReorderPlanLine,
  type ReorderProduct,
} from "../lib/reorder";
import { useT } from "@/i18n/LanguageProvider";
import { msg } from "@/i18n/translate";

const OUTCOME_TEXT: Record<ReorderPlanLine["outcome"], string> = {
  available: msg("Available"),
  price_changed: msg("Price changed"),
  reduced: msg("Fewer in stock"),
  out_of_stock: msg("Out of stock"),
  gone: msg("No longer sold here"),
};

const rupees = (value: number | null) => (value === null ? "" : `₹${value.toFixed(2)}`);

/**
 * Today's product for each SKU at the order's pharmacy. The backend matches `sku` as a part of
 * the code and lists published products only to customers, so the exact code is picked here.
 */
async function productsAt(storeCode: string, skus: string[]): Promise<Map<string, ReorderProduct | null>> {
  const found = new Map<string, ReorderProduct | null>();
  await Promise.all(
    [...new Set(skus.filter(Boolean))].map(async (sku) => {
      try {
        const page = await listProducts({ store: storeCode, sku, count: 50 });
        const match = page.products.find((product) => product.sku === sku);
        found.set(sku, match ? { sku: match.sku, name: match.name, price: match.price, inStock: match.inStock, stock: match.stock, rx: match.rx } : null);
      } catch {
        found.set(sku, null);
      }
    }),
  );
  return found;
}

// Order these again (customer frontend Phase 4, 4.1): first a sheet that lists every line with
// what changed since the order (price, stock, no longer sold, prescription), then only the
// available lines go into that pharmacy's cart, at today's price.
export function ReorderButton({
  storeCode,
  storeName,
  lines,
  acceptingOrders,
}: {
  storeCode: string;
  storeName: string;
  lines: ReorderCheckLine[];
  acceptingOrders?: boolean | null;
}) {
  const t = useT();
  const router = useRouter();
  const [checking, setChecking] = useState(false);
  const [adding, setAdding] = useState(false);
  const [plan, setPlan] = useState<ReorderPlanLine[] | null>(null);
  const closed = acceptingOrders === false;

  const check = async () => {
    setChecking(true);
    try {
      setPlan(planReorder(lines, await productsAt(storeCode, lines.map((line) => line.sku))));
    } finally {
      setChecking(false);
    }
  };

  const add = async () => {
    if (!plan) return;
    setAdding(true);
    try {
      const { added, failed } = await reorder(cart, { code: storeCode, name: storeName || null }, addableLines(plan));
      failed.forEach((line) => toast.error(`${line.name}: ${t(line.reason)}`));
      if (added.length) {
        toast.success(t(added.length === 1 ? "{count} item added to your cart" : "{count} items added to your cart", { count: added.length }));
        setPlan(null);
        router.push("/cart");
      }
    } finally {
      setAdding(false);
    }
  };

  const available = plan ? addableLines(plan).length : 0;

  return (
    <>
      <Button className="w-full rounded-full" onClick={check} disabled={checking || closed}>
        <RotateCcw className="w-4 h-4 mr-2" aria-hidden />
        {t(checking ? "Checking the items..." : "Order these again")}
      </Button>
      {closed && <p className="text-xs text-muted-foreground mt-1">{t("{storeName} is not accepting orders right now.", { storeName: storeName || t("This pharmacy") })}</p>}
      <Sheet open={plan !== null} onOpenChange={(open) => !open && setPlan(null)}>
        <SheetContent side="bottom" className="max-h-[85vh] overflow-y-auto">
          <SheetHeader>
            <SheetTitle>{t("Order these again from {storeName}", { storeName: storeName || t("this pharmacy") })}</SheetTitle>
          </SheetHeader>
          <ul className="mt-4 divide-y divide-border text-sm" aria-label={t("Items from this order")}>
            {(plan || []).map((line) => (
              <li key={`${line.sku}-${line.name}`} className="py-2 flex items-start justify-between gap-3">
                <div className="min-w-0">
                  <div className="font-medium">{line.name}</div>
                  <div className="text-xs text-muted-foreground">
                    {line.outcome === "price_changed" && t("Was {amount}, now {amount2}", { amount: rupees(line.oldPrice), amount2: rupees(line.newPrice) })}
                    {line.outcome === "reduced" && t("You ordered {ordered}; {quantity} can be added", { ordered: line.ordered, quantity: line.quantity })}
                    {line.outcome === "available" && t("{amount} each", { amount: rupees(line.newPrice) })}
                    {line.prescription && t(" · Prescription medicine: check with the pharmacy")}
                  </div>
                </div>
                <span className={line.quantity > 0 ? "text-success font-medium" : "text-muted-foreground"}>
                  {t(OUTCOME_TEXT[line.outcome])}
                </span>
              </li>
            ))}
          </ul>
          <Button className="w-full h-auto min-h-9 whitespace-normal rounded-full mt-4" onClick={add} disabled={adding || available === 0}>
            {adding
              ? t("Adding to cart...")
              : available === 0
                ? t("Nothing can be added")
                : t(available === 1 ? "Add {available} available item to cart" : "Add {available} available items to cart", { available })}
          </Button>
        </SheetContent>
      </Sheet>
    </>
  );
}
