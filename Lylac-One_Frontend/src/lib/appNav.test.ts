import { describe, expect, it } from "vitest";
import { appViewUrl, viewFromParams } from "./appNav";

describe("appViewUrl", () => {
  it("sends home to the root address", () => {
    expect(appViewUrl("home")).toBe("/");
    expect(appViewUrl("")).toBe("/");
  });

  it("puts the screen and its id in the query", () => {
    expect(appViewUrl("medicine", 42)).toBe("/?view=medicine&id=42");
    expect(appViewUrl("orders")).toBe("/?view=orders");
    expect(appViewUrl("orders", "")).toBe("/?view=orders");
  });

  it("keeps the store an order was placed at", () => {
    expect(appViewUrl("tracking", "7", { store: "NORTH" })).toBe("/?view=tracking&id=7&store=NORTH");
  });

  it("escapes values", () => {
    expect(appViewUrl("profile-sub", "a b&c")).toBe("/?view=profile-sub&id=a+b%26c");
  });
});

describe("viewFromParams", () => {
  it("reads an address back into a screen", () => {
    const params = new URLSearchParams("view=tracking&id=7&store=NORTH");
    expect(viewFromParams(params)).toEqual({ view: "tracking", id: "7", store: "NORTH", from: null });
  });

  it("treats a bare address as home", () => {
    expect(viewFromParams(new URLSearchParams("")).view).toBe("home");
  });

  it("round-trips with appViewUrl", () => {
    const url = appViewUrl("medicine", "9", { from: "default" });
    const params = new URLSearchParams(url.slice(2));
    expect(viewFromParams(params)).toEqual({ view: "medicine", id: "9", store: null, from: "default" });
  });
});
