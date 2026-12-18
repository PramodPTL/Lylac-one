import { describe, expect, it, vi } from "vitest";
import type { ReadableShoppingCart } from "@/types/api";
import {
  CART_CODE_KEY,
  CART_STORE_INFO_KEY,
  cartCount,
  createCartEngine,
  type CartApi,
  type CartStorage,
} from "./cartEngine";

// A fake backend cart: PUT sets a line's quantity, 0 removes it, like Shopizer's.
function fakeBackend() {
  const carts = new Map<string, Map<string, number>>();
  const prices: Record<string, number> = { PARA: 30, CROCIN: 45 };
  let next = 1;
  const calls: string[] = [];
  const view = (code: string): ReadableShoppingCart => {
    const lines = carts.get(code)!;
    const products = [...lines.entries()].map(([sku, quantity]) => ({
      id: sku === "PARA" ? 11 : 12,
      sku,
      quantity,
      price: prices[sku],
      subTotal: prices[sku] * quantity,
      description: { name: sku },
    }));
    const total = products.reduce((sum, p) => sum + p.subTotal, 0);
    return { code, products, subtotal: total, total, quantity: products.length } as ReadableShoppingCart;
  };
  const delay = () => new Promise((resolve) => setTimeout(resolve, 5));
  const api: CartApi = {
    createCart: vi.fn(async ({ productSku, quantity }) => {
      calls.push(`create ${productSku} ${quantity}`);
      await delay();
      const code = `cart-${next++}`;
      carts.set(code, new Map([[productSku, quantity]]));
      return view(code);
    }),
    updateCartItem: vi.fn(async ({ code, productSku, quantity }) => {
      calls.push(`put ${productSku} ${quantity}`);
      await delay();
      const lines = carts.get(code);
      if (!lines) throw { status: 404, message: "Cart not found", isNetwork: false };
      if (quantity <= 0) lines.delete(productSku);
      else lines.set(productSku, quantity);
      return view(code);
    }),
    getCart: vi.fn(async (code) => {
      await delay();
      if (!carts.has(code)) throw { status: 404, message: "Cart not found", isNetwork: false };
      return view(code);
    }),
    removeCartItem: vi.fn(async ({ code, sku }) => {
      calls.push(`delete ${sku}`);
      await delay();
      carts.get(code)!.delete(sku);
      return view(code);
    }),
    applyPromo: vi.fn(async ({ code }) => view(code)),
  };
  return { api, carts, calls };
}

function memoryStorage(initial: Record<string, string> = {}): CartStorage & { data: Record<string, string> } {
  const data = { ...initial };
  return {
    data,
    getItem: (key) => (key in data ? data[key] : null),
    setItem: (key, value) => {
      data[key] = value;
    },
    removeItem: (key) => {
      delete data[key];
    },
  };
}

const para = { id: 11, sku: "PARA", name: "Paracetamol" };
const crocin = { id: 12, sku: "CROCIN", name: "Crocin" };
const cityCare = { code: "CITYCARE", slug: "city-care", name: "City Care" };
const other = { code: "OTHER", slug: "other", name: "Other Pharmacy" };

describe("cart engine", () => {
  it("gives quantity 2 on the backend when the same item is added twice quickly", async () => {
    const { api, carts, calls } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());

    const first = engine.add(para, cityCare, 1);
    const second = engine.add(para, cityCare, 1);
    // The screen shows 2 before the backend answers.
    expect(engine.quantityOf(11)).toBe(2);
    await Promise.all([first, second]);

    expect(api.createCart).toHaveBeenCalledTimes(1);
    expect(calls).toEqual(["create PARA 1", "put PARA 2"]);
    expect(carts.get("cart-1")!.get("PARA")).toBe(2);
    expect(engine.getState().pending).toEqual({});
    expect(engine.quantityOf(11)).toBe(2);
    expect(cartCount(engine.getState())).toBe(2);
    expect(engine.getState().total).toBe(60);
  });

  it("removes the line when the quantity goes to 0", async () => {
    const { api, carts } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());
    await engine.add(para, cityCare, 1);
    await engine.add(crocin, cityCare, 1);
    await engine.add(para, cityCare, -1);
    expect([...carts.get("cart-1")!.keys()]).toEqual(["CROCIN"]);
    expect(engine.getState().lines.map((line) => line.sku)).toEqual(["CROCIN"]);
  });

  it("remembers the cart and its store and reads it back", async () => {
    const { api } = fakeBackend();
    const storage = memoryStorage({ "lylac-cart": "[{\"id\":1}]", "lylac-current-store": "x" });
    const engine = createCartEngine(api, storage);
    await engine.add(para, cityCare, 3);
    expect(storage.data[CART_CODE_KEY]).toBe("cart-1");
    expect(JSON.parse(storage.data[CART_STORE_INFO_KEY])).toEqual(cityCare);

    const again = createCartEngine(api, storage);
    await again.init();
    expect(again.getState().store).toEqual(cityCare);
    expect(again.quantityOf(11, "CITYCARE")).toBe(3);
    expect(again.quantityOf(11, "OTHER")).toBe(0);
    // The old local carts are dropped.
    expect(storage.data["lylac-cart"]).toBeUndefined();
    expect(storage.data["lylac-current-store"]).toBeUndefined();
  });

  it("forgets a cart the backend no longer has", async () => {
    const { api } = fakeBackend();
    const storage = memoryStorage({ [CART_CODE_KEY]: "gone", [CART_STORE_INFO_KEY]: JSON.stringify(cityCare) });
    const engine = createCartEngine(api, storage);
    await engine.init();
    expect(engine.getState().code).toBeNull();
    expect(engine.getState().ready).toBe(true);
    expect(storage.data[CART_CODE_KEY]).toBeUndefined();
  });

  it("forgets a cart that was checked out", async () => {
    const { api } = fakeBackend();
    (api.getCart as ReturnType<typeof vi.fn>).mockResolvedValueOnce({ code: "done", order: 42, products: [] });
    const engine = createCartEngine(api, memoryStorage({ [CART_CODE_KEY]: "done" }));
    await engine.init();
    expect(engine.getState().code).toBeNull();
  });

  it("starts a new cart when the saved one was lost on the backend", async () => {
    const { api, carts } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());
    await engine.add(para, cityCare, 1);
    carts.delete("cart-1");
    await engine.add(crocin, cityCare, 1);
    expect(engine.getState().code).toBe("cart-2");
    expect(engine.getState().lines.map((line) => line.sku)).toEqual(["CROCIN"]);
  });

  it("refuses an item from another store while the cart has items", async () => {
    const { api } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());
    await engine.add(para, cityCare, 1);
    expect(engine.belongsToOtherStore("OTHER")).toBe(true);
    await expect(engine.add(crocin, other, 1)).rejects.toThrow(/City Care/);
    expect(engine.getState().pending).toEqual({});

    engine.reset();
    await engine.add(crocin, other, 1);
    expect(engine.getState().store).toEqual(other);
  });

  it("refuses an item without a SKU", async () => {
    const { api } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());
    await expect(engine.add({ id: "mock-1" }, cityCare, 1)).rejects.toThrow(/cannot be ordered online/);
    expect(api.createCart).not.toHaveBeenCalled();
  });

  it("keeps working after a failed call", async () => {
    const { api } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());
    (api.createCart as ReturnType<typeof vi.fn>).mockRejectedValueOnce({ status: 500, message: "Down", isNetwork: false });
    await expect(engine.add(para, cityCare, 1)).rejects.toMatchObject({ message: "Down" });
    expect(engine.getState().error).toBe("Down");
    expect(engine.quantityOf(11)).toBe(0);
    await engine.add(para, cityCare, 1);
    expect(engine.quantityOf(11)).toBe(1);
    expect(engine.getState().error).toBeNull();
  });

  it("removes a line and applies a promo through the backend", async () => {
    const { api } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());
    await engine.add(para, cityCare, 2);
    await engine.applyPromo(" SAVE10 ");
    expect(api.applyPromo).toHaveBeenCalledWith({ code: "cart-1", promo: "SAVE10", store: "CITYCARE" });
    await engine.remove(para);
    expect(engine.getState().lines).toEqual([]);
  });
});

describe("cartViewItems", () => {
  it("lists lines with numeric ids and the quantities being saved", async () => {
    const { api } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());
    await engine.add(para, cityCare, 1);
    const adding = engine.add(para, cityCare, 1);
    const { cartViewItems } = await import("./cartEngine");
    expect(cartViewItems(engine.getState())).toMatchObject([{ id: 11, sku: "PARA", qty: 2, storeCode: "CITYCARE" }]);
    await adding;
  });
});

describe("totalLines", () => {
  it("labels the backend totals and puts the grand total last", async () => {
    const { totalLines } = await import("./cartEngine");
    const lines = totalLines(
      {
        totals: [
          { code: "order.total.total", value: 130, text: "₹130.00" },
          { code: "order.total.subtotal", value: 100, text: "₹100.00" },
          { code: "order.total.shipping", value: 30 },
        ],
        subtotal: 100,
        total: 130,
      },
      "INR",
    );
    expect(lines.map((line) => [line.label, line.amount, line.grand])).toEqual([
      ["Subtotal", "₹100.00", false],
      ["Delivery", "₹30.00", false],
      ["Total", "₹130.00", true],
    ]);
  });

  it("falls back to the cart's subtotal and total", async () => {
    const { totalLines } = await import("./cartEngine");
    expect(totalLines({ totals: [], subtotal: 10, total: 10 }, null).map((line) => line.amount)).toEqual([
      "10.00",
      "10.00",
    ]);
  });
});
