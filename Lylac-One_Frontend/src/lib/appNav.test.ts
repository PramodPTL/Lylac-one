import { describe, expect, it } from "vitest";
import { appViewUrl, movedScreenUrl, screenFromAddress, screenFromPath, viewFromParams } from "./appNav";

describe("appViewUrl", () => {
  it("sends home to the root address", () => {
    expect(appViewUrl("home")).toBe("/");
    expect(appViewUrl("")).toBe("/");
  });

  it("puts the screen and its id in the query", () => {
    expect(appViewUrl("medicine", 42)).toBe("/?view=medicine&id=42");
    expect(appViewUrl("recent-shops", "")).toBe("/?view=recent-shops");
  });

  it("keeps the store an order was placed at", () => {
    expect(appViewUrl("tracking", "7", { store: "NORTH" })).toBe("/account/orders/7?store=NORTH");
  });

  it("escapes values", () => {
    expect(appViewUrl("profile-sub", "a b&c")).toBe("/?view=profile-sub&id=a+b%26c");
  });
});

describe("screens with an address of their own", () => {
  it("are reached by it, and read back from it", () => {
    for (const [view, id, address] of [
      ["categories", null, "/categories"], ["profile", null, "/account"], ["orders", null, "/account/orders"],
      ["wishlist", null, "/account/wishlist"], ["settings", null, "/account/settings"], ["tracking", "7", "/account/orders/7"],
      ["profile-sub", "addresses", "/account/addresses"], ["profile-sub", "notifications", "/account/notifications"],
      ["profile-sub", "pharmacies", "/account/pharmacies"],
    ] as const) {
      expect(appViewUrl(view, id)).toBe(address);
      expect(screenFromPath(address)).toEqual({ view, id });
    }
  });

  it("do not include unknown or hidden ones", () => {
    for (const path of ["/", "/account/wallet", "/account/orders/abc", "/account/orders/7/8", "/account/addresses/1", "/accounts", "/account/constructor"]) {
      expect(screenFromPath(path), path).toBeNull();
    }
    expect(appViewUrl("profile-sub", "wallet")).toBe("/?view=profile-sub&id=wallet");
  });

  it("take over from the old addresses, with the filters", () => {
    const moved = (query: string) => movedScreenUrl(new URLSearchParams(query));
    expect(moved("view=orders&status=active&pharmacy=CITYCARE")).toBe("/account/orders?status=active&pharmacy=CITYCARE");
    expect(moved("view=tracking&id=7&store=NORTH")).toBe("/account/orders/7?store=NORTH");
    expect(moved("view=profile")).toBe("/account");
    for (const query of ["", "view=search&q=vitamin", "view=tracking", "view=profile-sub&id=wallet", "view=constructor", "view=auth"]) {
      expect(moved(query), query).toBeNull();
    }
  });

  it("are read from the path first, then from the query", () => {
    expect(screenFromAddress("/account/orders/7", new URLSearchParams("store=NORTH"))).toEqual({ view: "tracking", id: "7", store: "NORTH", from: null });
    expect(screenFromAddress("/", new URLSearchParams("view=search")).view).toBe("search");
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
