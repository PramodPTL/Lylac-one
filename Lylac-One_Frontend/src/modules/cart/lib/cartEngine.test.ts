import { describe, expect, it, vi } from "vitest";
import type { ReadableShoppingCart } from "@/types/api";
import {
  CARTS_KEY,
  CART_CODE_KEY,
  CART_STORE_INFO_KEY,
  cartCount,
  createCartEngine,
  filledCarts,
  formatMoney,
  goodsTotal,
  groupTotal,
  totalLines,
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

const cartOf = (engine: ReturnType<typeof createCartEngine>, code: string) => engine.cartFor(code);

describe("cart engine", () => {
  it("gives quantity 2 on the backend when the same item is added twice quickly", async () => {
    const { api, carts, calls } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());

    const first = engine.add(para, cityCare, 1);
    const second = engine.add(para, cityCare, 1);
    // The screen shows 2 before the backend answers.
    expect(engine.quantityOf(11, "CITYCARE")).toBe(2);
    await Promise.all([first, second]);

    expect(api.createCart).toHaveBeenCalledTimes(1);
    expect(calls).toEqual(["create PARA 1", "put PARA 2"]);
    expect(carts.get("cart-1")!.get("PARA")).toBe(2);
    expect(engine.getState().pending).toEqual({});
    expect(engine.quantityOf(11, "CITYCARE")).toBe(2);
    expect(cartCount(engine.getState())).toBe(2);
    expect(cartOf(engine, "CITYCARE")!.total).toBe(60);
  });

  it("removes the line when the quantity goes to 0", async () => {
    const { api, carts } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());
    await engine.add(para, cityCare, 1);
    await engine.add(crocin, cityCare, 1);
    await engine.add(para, cityCare, -1);
    expect([...carts.get("cart-1")!.keys()]).toEqual(["CROCIN"]);
    expect(cartOf(engine, "CITYCARE")!.lines.map((line) => line.sku)).toEqual(["CROCIN"]);
  });

  it("keeps one cart per pharmacy, side by side", async () => {
    const { api, carts } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());
    await engine.add(para, cityCare, 1);
    await engine.add(para, other, 2);
    await engine.add(crocin, cityCare, 1);

    const state = engine.getState();
    expect(state.carts.map((cart) => [cart.store.code, cart.code])).toEqual([
      ["CITYCARE", "cart-1"],
      ["OTHER", "cart-2"],
    ]);
    expect([...carts.get("cart-1")!.entries()]).toEqual([["PARA", 1], ["CROCIN", 1]]);
    expect([...carts.get("cart-2")!.entries()]).toEqual([["PARA", 2]]);
    // The same product id counts separately in each store.
    expect(engine.quantityOf(11, "CITYCARE")).toBe(1);
    expect(engine.quantityOf(11, "OTHER")).toBe(2);
    expect(cartCount(state)).toBe(4);
    expect(groupTotal(state)).toBe(30 + 45 + 60);
    expect(filledCarts(state)).toHaveLength(2);
  });

  it("forgets one pharmacy's cart and keeps the others", async () => {
    const { api } = fakeBackend();
    const storage = memoryStorage();
    const engine = createCartEngine(api, storage);
    await engine.add(para, cityCare, 1);
    await engine.add(crocin, other, 1);
    engine.forget("CITYCARE");
    expect(engine.getState().carts.map((cart) => cart.store.code)).toEqual(["OTHER"]);
    expect(JSON.parse(storage.data[CARTS_KEY])).toEqual([{ code: "cart-2", store: other }]);
    engine.reset();
    expect(engine.getState().carts).toEqual([]);
    expect(storage.data[CARTS_KEY]).toBeUndefined();
  });

  it("remembers the carts and their stores and reads them back", async () => {
    const { api } = fakeBackend();
    const storage = memoryStorage({ "lylac-cart": "[{\"id\":1}]", "lylac-current-store": "x" });
    const engine = createCartEngine(api, storage);
    await engine.add(para, cityCare, 3);
    await engine.add(crocin, other, 1);
    expect(JSON.parse(storage.data[CARTS_KEY])).toEqual([
      { code: "cart-1", store: cityCare },
      { code: "cart-2", store: other },
    ]);

    const again = createCartEngine(api, storage);
    await again.init();
    expect(again.getState().carts.map((cart) => cart.store)).toEqual([cityCare, other]);
    expect(again.quantityOf(11, "CITYCARE")).toBe(3);
    expect(again.quantityOf(12, "OTHER")).toBe(1);
    // The old local carts are dropped.
    expect(storage.data["lylac-cart"]).toBeUndefined();
    expect(storage.data["lylac-current-store"]).toBeUndefined();
  });

  it("moves the one-store cart of phase 5 into the list", async () => {
    const { api } = fakeBackend();
    const engine0 = createCartEngine(api, memoryStorage());
    await engine0.add(para, cityCare, 2);
    const storage = memoryStorage({ [CART_CODE_KEY]: "cart-1", [CART_STORE_INFO_KEY]: JSON.stringify(cityCare) });
    const engine = createCartEngine(api, storage);
    await engine.init();
    expect(engine.quantityOf(11, "CITYCARE")).toBe(2);
    expect(storage.data[CART_CODE_KEY]).toBeUndefined();
    expect(JSON.parse(storage.data[CARTS_KEY])).toEqual([{ code: "cart-1", store: cityCare }]);
  });

  it("forgets a cart the backend no longer has", async () => {
    const { api } = fakeBackend();
    const storage = memoryStorage({ [CARTS_KEY]: JSON.stringify([{ code: "gone", store: cityCare }]) });
    const engine = createCartEngine(api, storage);
    await engine.init();
    expect(engine.getState().carts).toEqual([]);
    expect(engine.getState().ready).toBe(true);
    expect(storage.data[CARTS_KEY]).toBeUndefined();
  });

  it("forgets a cart that was checked out", async () => {
    const { api } = fakeBackend();
    (api.getCart as ReturnType<typeof vi.fn>).mockResolvedValueOnce({ code: "done", order: 42, products: [] });
    const engine = createCartEngine(api, memoryStorage({ [CARTS_KEY]: JSON.stringify([{ code: "done", store: cityCare }]) }));
    await engine.init();
    expect(engine.getState().carts).toEqual([]);
  });

  it("starts a new cart when the saved one was lost on the backend", async () => {
    const { api, carts } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());
    await engine.add(para, cityCare, 1);
    carts.delete("cart-1");
    await engine.add(crocin, cityCare, 1);
    expect(cartOf(engine, "CITYCARE")!.code).toBe("cart-2");
    expect(cartOf(engine, "CITYCARE")!.lines.map((line) => line.sku)).toEqual(["CROCIN"]);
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
    expect(engine.quantityOf(11, "CITYCARE")).toBe(0);
    await engine.add(para, cityCare, 1);
    expect(engine.quantityOf(11, "CITYCARE")).toBe(1);
    expect(engine.getState().error).toBeNull();
  });

  it("removes a line and applies a promo through the store's cart", async () => {
    const { api } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());
    await engine.add(para, cityCare, 2);
    await engine.applyPromo("CITYCARE", " SAVE10 ");
    expect(api.applyPromo).toHaveBeenCalledWith({ code: "cart-1", promo: "SAVE10", store: "CITYCARE" });
    await expect(engine.applyPromo("OTHER", "SAVE10")).rejects.toThrow(/empty/);
    await engine.remove(para, "CITYCARE");
    expect(cartOf(engine, "CITYCARE")!.lines).toEqual([]);
    expect(filledCarts(engine.getState())).toEqual([]);
  });
});

describe("cartViewItems", () => {
  it("lists every store's lines with numeric ids and the quantities being saved", async () => {
    const { api } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());
    await engine.add(para, cityCare, 1);
    await engine.add(crocin, other, 1);
    const adding = engine.add(para, cityCare, 1);
    const { cartViewItems } = await import("./cartEngine");
    expect(cartViewItems(engine.getState())).toMatchObject([
      { id: 11, sku: "PARA", qty: 2, storeCode: "CITYCARE" },
      { id: 12, sku: "CROCIN", qty: 1, storeCode: "OTHER" },
    ]);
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
      "₹10.00",
      "₹10.00",
    ]);
  });
});

describe("cart engine onAdded (recently visited shops)", () => {
  it("tells once per successful add, and not for a decrease or a failure", async () => {
    const { api } = fakeBackend();
    const onAdded = vi.fn();
    const engine = createCartEngine(api, memoryStorage(), onAdded);
    await engine.add(para, cityCare, 2);
    await engine.add(para, cityCare, -1);
    expect(onAdded.mock.calls).toEqual([["CITYCARE"]]);

    vi.mocked(api.updateCartItem).mockRejectedValueOnce({ status: 500, message: "down" });
    await expect(engine.add(para, cityCare, 1)).rejects.toBeTruthy();
    expect(onAdded).toHaveBeenCalledTimes(1);
  });

  it("keeps the add when the listener throws", async () => {
    const { api, carts } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage(), () => {
      throw new Error("tracking is down");
    });
    await expect(engine.add(para, cityCare, 1)).resolves.toBeUndefined();
    expect(carts.get("cart-1")!.get("PARA")).toBe(1);
  });
});

describe("syncAccount (ADR 0042)", () => {
  const store = (code: string) => ({ code, name: code.toUpperCase() });

  it("claims the device's carts, takes merged answers and shows the account's other carts", async () => {
    const { api, carts } = fakeBackend();
    carts.set("device-a", new Map([["PARA", 1]]));
    carts.set("account-a", new Map([["PARA", 2], ["CROCIN", 1]]));
    carts.set("account-b", new Map([["CROCIN", 3]]));
    const storage = memoryStorage({
      [CARTS_KEY]: JSON.stringify([{ code: "device-a", store: store("a") }]),
    });
    api.claimCart = vi.fn(async (code: string) => {
      expect(code).toBe("device-a");
      const merged = carts.get("account-a")!;
      merged.set("PARA", 3);
      carts.delete("device-a");
      return { cart: await api.getCart("account-a"), merged: true, reduced: ["CROCIN"] };
    });
    api.listAccountCarts = vi.fn(async () => [
      { code: "account-a", storeCode: "a", itemCount: 4 },
      { code: "account-b", storeCode: "b", storeName: "B Pharmacy", itemCount: 3 },
    ]);
    const engine = createCartEngine(api, storage);

    const result = await engine.syncAccount();

    expect(result).toEqual({ merged: 1, reduced: ["CROCIN"], added: 1 });
    expect(engine.getState().carts.map((c) => c.code)).toEqual(["account-a", "account-b"]);
    expect(engine.cartFor("a")?.lines.find((l) => l.sku === "PARA")?.quantity).toBe(3);
    expect(engine.cartFor("b")?.store.name).toBe("B Pharmacy");
    expect(JSON.parse(storage.data[CARTS_KEY]).map((c: { code: string }) => c.code)).toEqual(["account-a", "account-b"]);
  });

  it("forgets a device cart that is gone, ordered or another account's", async () => {
    const { api, carts } = fakeBackend();
    carts.set("theirs", new Map([["PARA", 1]]));
    const storage = memoryStorage({ [CARTS_KEY]: JSON.stringify([{ code: "theirs", store: store("a") }]) });
    api.claimCart = vi.fn(async () => {
      throw { status: 404, message: "Cart not found", isNetwork: false };
    });
    api.listAccountCarts = vi.fn(async () => []);
    const engine = createCartEngine(api, storage);

    expect(await engine.syncAccount()).toEqual({ merged: 0, reduced: [], added: 0 });
    expect(engine.getState().carts).toEqual([]);
    expect(storage.data[CARTS_KEY]).toBeUndefined();
  });

  it("starts a new cart when the old one was ordered elsewhere (409)", async () => {
    const { api } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());
    await engine.add({ id: 11, sku: "PARA" }, store("a"), 1);
    (api.updateCartItem as ReturnType<typeof vi.fn>).mockRejectedValueOnce({ status: 409, message: "ordered" });
    await engine.add({ id: 11, sku: "PARA" }, store("a"), 1);
    expect(api.createCart).toHaveBeenCalledTimes(2);
    expect(engine.cartFor("a")?.code).toBe("cart-2");
  });

  it("does nothing for a guest engine without the account calls", async () => {
    const { api } = fakeBackend();
    const engine = createCartEngine(api, memoryStorage());
    expect(await engine.syncAccount()).toEqual({ merged: 0, reduced: [], added: 0 });
  });
});

describe("offers on the cart (storefront plan R3)", () => {
  it("keeps the offer, removes the code through the store's cart and labels the saving", async () => {
    const { api } = fakeBackend();
    const offered = (code: string): ReadableShoppingCart => ({
      code, subtotal: 54, total: 54, promoCode: "SAVE10",
      offer: { code: "SAVE10", discount: 6, valid: true },
      products: [{ id: 11, sku: "PARA", quantity: 2, price: 30, subTotal: 60, description: { name: "Paracetamol" } }],
      totals: [
        { code: "order.total.subtotal", value: 60 },
        { code: "order.total.discount", value: 6, text: "SAVE10" },
        { code: "order.total.total", value: 54 },
      ],
    });
    api.applyPromo = vi.fn(async ({ code }) => offered(code));
    api.removePromo = vi.fn(async ({ code }) => ({ code, subtotal: 60, total: 60, promoCode: null, products: offered(code).products }));
    const engine = createCartEngine(api, memoryStorage());
    await engine.add(para, cityCare, 2);
    await engine.applyPromo("CITYCARE", "save10");
    const cart = filledCarts(engine.getState())[0];
    expect(cart.offer).toEqual({ code: "SAVE10", discount: 6, valid: true });
    expect(goodsTotal(cart)).toBe(60);
    expect(totalLines(cart, "INR").map((line) => [line.label, line.amount])).toEqual([
      ["Subtotal", "₹60.00"], ["Offer SAVE10", "−₹6.00"], ["Total", "₹54.00"],
    ]);
    await engine.removePromo("CITYCARE");
    expect(api.removePromo).toHaveBeenCalledWith({ code: "cart-1", store: "CITYCARE" });
    expect(filledCarts(engine.getState())[0].promoCode).toBeNull();
    expect(filledCarts(engine.getState())[0].offer).toBeNull();
  });
});

describe("formatMoney", () => {
  it("shows rupees, also when the backend sent no currency", () => {
    expect(formatMoney(1250, "INR")).toBe("₹1,250.00");
    expect(formatMoney(1250, null)).toBe("₹1,250.00");
    expect(formatMoney(125000)).toBe("₹1,25,000.00");
  });

  it("shows the plain number for a code it does not know", () => {
    expect(formatMoney(1250, "not a code")).toBe("1250.00");
  });
});
