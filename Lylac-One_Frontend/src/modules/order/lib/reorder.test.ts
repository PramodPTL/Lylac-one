import { describe, expect, it, vi } from "vitest";
import { createCartEngine, type CartApi } from "@/modules/cart/lib/cartEngine";
import { reorder } from "./reorder";

const cartOf = (lines: Record<string, number>) => ({
  code: "c1",
  products: Object.entries(lines).map(([sku, quantity], id) => ({ id: id + 1, sku, quantity, price: 10 })),
});

function engineWith(lines: Record<string, number>) {
  const api: CartApi = {
    createCart: vi.fn(async ({ productSku, quantity }) => {
      lines[productSku] = quantity;
      return cartOf(lines);
    }),
    updateCartItem: vi.fn(async ({ productSku, quantity }) => {
      if (productSku === "GONE") throw { status: 404 + 0, message: "Not sold any more" };
      lines[productSku] = quantity;
      return cartOf(lines);
    }),
    getCart: vi.fn(async () => cartOf(lines)),
    removeCartItem: vi.fn(async () => cartOf(lines)),
    applyPromo: vi.fn(async () => cartOf(lines)),
  };
  return { api, engine: createCartEngine(api, null) };
}

describe("reorder", () => {
  it("adds every line with its quantity to the pharmacy's cart", async () => {
    const lines: Record<string, number> = {};
    const { engine } = engineWith(lines);
    const result = await reorder(engine, { code: "CITYCARE" }, [
      { sku: "PARA", name: "Paracetamol", quantity: 2 },
      { sku: "VITC", name: "Vitamin C", quantity: 1 },
    ]);
    expect(lines).toEqual({ PARA: 2, VITC: 1 });
    expect(result).toEqual({ added: ["Paracetamol", "Vitamin C"], failed: [] });
  });

  it("reports a line that cannot be added and keeps going", async () => {
    const lines: Record<string, number> = {};
    const { api, engine } = engineWith(lines);
    vi.mocked(api.createCart).mockRejectedValueOnce({ status: 400, message: "Out of stock" });
    const result = await reorder(engine, { code: "CITYCARE" }, [
      { sku: "OUT", name: "Cough syrup", quantity: 1 },
      { sku: "", name: "Old item", quantity: 1 },
      { sku: "PARA", name: "Paracetamol", quantity: 3 },
    ]);
    expect(result.added).toEqual(["Paracetamol"]);
    expect(result.failed.map((line) => line.name)).toEqual(["Cough syrup", "Old item"]);
    expect(lines).toEqual({ PARA: 3 });
  });
});
