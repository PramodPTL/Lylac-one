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

describe("reorder check (Phase 4, 4.1)", () => {
  const product = (over: Partial<import("./reorder").ReorderProduct> = {}) => ({
    sku: "PCM",
    name: "Paracetamol",
    price: 30,
    inStock: true,
    stock: 10,
    rx: false,
    ...over,
  });

  it("names every difference before anything is added", async () => {
    const { planReorder, addableLines } = await import("./reorder");
    const products = new Map([
      ["PCM", product()],
      ["VITC", product({ sku: "VITC", price: 140 })],
      ["ZINC", product({ sku: "ZINC", inStock: false, stock: 0 })],
      ["ORS", product({ sku: "ORS", stock: 2 })],
      ["AMOX", product({ sku: "AMOX", rx: true })],
      ["GONE", null],
    ]);
    const plan = planReorder(
      [
        { sku: "PCM", name: "Paracetamol", quantity: 2, price: "₹30.00" },
        { sku: "VITC", name: "Vitamin C", quantity: 1, price: "₹120.00" },
        { sku: "ZINC", name: "Zinc", quantity: 1, price: "₹80.00" },
        { sku: "ORS", name: "ORS", quantity: 5, price: "₹45.00" },
        { sku: "AMOX", name: "Amoxicillin", quantity: 1, price: "₹30.00" },
        { sku: "GONE", name: "Old syrup", quantity: 1, price: "₹95.00" },
        { sku: "", name: "No SKU", quantity: 1 },
      ],
      products,
    );
    expect(plan.map((line) => [line.sku, line.outcome, line.quantity])).toEqual([
      ["PCM", "available", 2],
      ["VITC", "price_changed", 1],
      ["ZINC", "out_of_stock", 0],
      ["ORS", "reduced", 2],
      ["AMOX", "available", 1],
      ["GONE", "gone", 0],
      ["", "gone", 0],
    ]);
    expect(plan[1]).toMatchObject({ oldPrice: 120, newPrice: 140 });
    expect(plan[4].prescription).toBe(true);
    expect(addableLines(plan).map((line) => [line.sku, line.quantity])).toEqual([
      ["PCM", 2],
      ["VITC", 1],
      ["ORS", 2],
      ["AMOX", 1],
    ]);
  });
});
