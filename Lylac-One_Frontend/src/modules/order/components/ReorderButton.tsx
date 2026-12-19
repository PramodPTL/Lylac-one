"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { RotateCcw } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { cart } from "@/modules/cart/hooks/useCart";
import { reorder, type ReorderLine } from "../lib/reorder";

export function ReorderButton({
  storeCode,
  storeName,
  lines,
}: {
  storeCode: string;
  storeName: string;
  lines: ReorderLine[];
}) {
  const router = useRouter();
  const [busy, setBusy] = useState(false);

  const orderAgain = async () => {
    setBusy(true);
    try {
      const { added, failed } = await reorder(cart, { code: storeCode, name: storeName || null }, lines);
      failed.forEach((line) => toast.error(`${line.name}: ${line.reason}`));
      if (added.length) {
        toast.success(`${added.length} ${added.length === 1 ? "item" : "items"} added to your cart`);
        router.push("/cart");
      }
    } finally {
      setBusy(false);
    }
  };

  return (
    <Button className="w-full rounded-full" onClick={orderAgain} disabled={busy}>
      <RotateCcw className="w-4 h-4 mr-2" aria-hidden />
      {busy ? "Adding to cart..." : "Order these again"}
    </Button>
  );
}
