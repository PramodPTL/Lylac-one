import { afterEach, describe, expect, it } from "vitest";
import type { AxiosAdapter } from "axios";
import api from "@/lib/api";
import { createCartEngine } from "../lib/cartEngine";
import * as cartService from "./cart.service";

const original = api.defaults.adapter;
afterEach(() => {
  api.defaults.adapter = original;
});

/** ShoppingCartApi as written: DELETE answers 204 with no body unless ?body=true. */
function backend(lines: Map<string, number>): AxiosAdapter {
  const view = () => ({
    code: "c1",
    products: [...lines].map(([sku, quantity]) => ({ id: sku === "A" ? 1 : 2, sku, quantity, price: 10 })),
  });
  return async (config) => {
    const answer = (status: number, data: unknown) => ({ data, status, statusText: "", headers: {}, config });
    const body = config.data ? (JSON.parse(config.data) as { product: string; quantity: number }) : null;
    if (config.method === "delete") {
      lines.delete(config.url!.split("/").pop()!);
      if (!config.params?.body) return answer(204, "");
      return answer(200, lines.size ? view() : "");
    }
    if (body) lines.set(body.product, body.quantity);
    return answer(200, view());
  };
}

describe("removing a cart line", () => {
  const store = { code: "CITY" };

  it("keeps the pharmacy's other items", async () => {
    api.defaults.adapter = backend(new Map());
    const engine = createCartEngine(cartService, null);
    await engine.add({ id: 1, sku: "A" }, store, 1);
    await engine.add({ id: 2, sku: "B" }, store, 1);
    await engine.remove({ id: 1, sku: "A" }, "CITY");
    expect(engine.cartFor("CITY")?.lines.map((line) => line.sku)).toEqual(["B"]);
  });

  it("leaves no lines when the last one goes", async () => {
    const lines = new Map<string, number>();
    api.defaults.adapter = backend(lines);
    const engine = createCartEngine(cartService, null);
    await engine.add({ id: 1, sku: "A" }, store, 1);
    await engine.remove({ id: 1, sku: "A" }, "CITY");
    expect(engine.cartFor("CITY")?.lines ?? []).toEqual([]);
  });
});
