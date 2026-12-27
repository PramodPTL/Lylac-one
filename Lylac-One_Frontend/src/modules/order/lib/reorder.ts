import { errorMessage, type CartEngine, type CartStoreRef } from "@/modules/cart/lib/cartEngine";
import { msg } from "@/i18n/translate";

export interface ReorderLine {
  sku: string;
  name: string;
  quantity: number;
}

export interface ReorderResult {
  added: string[];
  failed: { name: string; reason: string }[];
}

/**
 * Puts a past order's lines back into that pharmacy's cart, one after another, at today's price.
 * A line the pharmacy can no longer sell is reported; the others still go in.
 */
export async function reorder(
  engine: Pick<CartEngine, "init" | "add" | "cartFor">,
  store: CartStoreRef,
  lines: ReorderLine[],
): Promise<ReorderResult> {
  // Read the saved carts first, so a pharmacy's existing cart is added to, not replaced.
  await engine.init();
  const result: ReorderResult = { added: [], failed: [] };
  for (const line of lines) {
    if (!line.sku) {
      result.failed.push({ name: line.name, reason: msg("It cannot be ordered online.") });
      continue;
    }
    try {
      // An order line has no product id; the cart matches a line by its SKU.
      await engine.add({ id: line.sku, sku: line.sku, name: line.name }, engine.cartFor(store.code)?.store || store, line.quantity);
      result.added.push(line.name);
    } catch (error) {
      result.failed.push({ name: line.name, reason: errorMessage(error, msg("Could not add it.")) });
    }
  }
  return result;
}

// ---- Reorder check (customer frontend Phase 4, 4.1) ----
// Before anything goes into the cart, each past line is compared with what the pharmacy sells
// today, so the customer sees every difference first.

export type ReorderOutcome = "available" | "price_changed" | "reduced" | "out_of_stock" | "gone";

export interface ReorderCheckLine extends ReorderLine {
  /** The unit price on the order, as the backend showed it (e.g. "₹30.00"); may be empty. */
  price?: string;
}

/** Today's product at the order's pharmacy, or null when it is no longer sold there. */
export interface ReorderProduct {
  sku: string | null | undefined;
  name: string;
  price: number;
  inStock: boolean;
  stock: number | null;
  rx: boolean;
}

export interface ReorderPlanLine {
  name: string;
  sku: string;
  outcome: ReorderOutcome;
  /** What would go into the cart (0 when nothing can). */
  quantity: number;
  ordered: number;
  oldPrice: number | null;
  newPrice: number | null;
  prescription: boolean;
}

function displayPrice(value: string | undefined): number | null {
  if (!value) return null;
  const amount = parseFloat(value.replace(/[^\d.]/g, ""));
  return Number.isFinite(amount) ? amount : null;
}

/** Compares each line with today's product; nothing is added here. */
export function planReorder(lines: ReorderCheckLine[], products: Map<string, ReorderProduct | null>): ReorderPlanLine[] {
  return lines.map((line) => {
    const product = line.sku ? products.get(line.sku) ?? null : null;
    const base = {
      name: line.name,
      sku: line.sku,
      ordered: line.quantity,
      oldPrice: displayPrice(line.price),
      newPrice: product ? product.price : null,
      prescription: product?.rx === true,
    };
    if (!product || !line.sku) return { ...base, outcome: "gone" as const, quantity: 0 };
    if (!product.inStock || product.stock === 0) return { ...base, outcome: "out_of_stock" as const, quantity: 0 };
    // The cart refuses more than the stock; the product's order limits are not enforced (C7).
    const quantity = product.stock !== null ? Math.min(line.quantity, product.stock) : line.quantity;
    if (quantity < line.quantity) return { ...base, outcome: "reduced" as const, quantity };
    const changed = base.oldPrice !== null && Math.abs(base.oldPrice - product.price) >= 0.01;
    return { ...base, outcome: changed ? ("price_changed" as const) : ("available" as const), quantity };
  });
}

/** The lines that can go into the cart, with the quantities the plan allows. */
export function addableLines(plan: ReorderPlanLine[]): ReorderLine[] {
  return plan.filter((line) => line.quantity > 0).map((line) => ({ sku: line.sku, name: line.name, quantity: line.quantity }));
}
