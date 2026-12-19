import { errorMessage, type CartEngine, type CartStoreRef } from "@/modules/cart/lib/cartEngine";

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
      result.failed.push({ name: line.name, reason: "It cannot be ordered online." });
      continue;
    }
    try {
      // An order line has no product id; the cart matches a line by its SKU.
      await engine.add({ id: line.sku, sku: line.sku, name: line.name }, engine.cartFor(store.code)?.store || store, line.quantity);
      result.added.push(line.name);
    } catch (error) {
      result.failed.push({ name: line.name, reason: errorMessage(error, "Could not add it.") });
    }
  }
  return result;
}
