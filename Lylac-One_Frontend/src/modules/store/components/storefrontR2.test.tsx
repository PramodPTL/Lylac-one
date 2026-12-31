import { afterEach, describe, expect, it, vi } from "vitest";
import { act, cleanup, fireEvent, render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useState } from "react";

const service = vi.hoisted(() => ({ autocomplete: vi.fn() }));
vi.mock("@/modules/medicine/services/medicine.service", () => service);

import { MedicineCard, type CardProduct } from "./Cards";
import { StoreBottomBar } from "./StoreOverlays";
import { amountToFreeDelivery, FreeDeliveryHint } from "./FreeDeliveryHint";
import { nameMatches, StoreSearchBox, type SearchExtras } from "./StoreSearchBox";
import { failedChangeMessage } from "../lib/cartMessages";

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
});

const product: CardProduct = {
  id: 1,
  sku: "PCM-500",
  name: "Paracetamol 500",
  brand: "Acme",
  pack: "10 tablets",
  image: null,
  price: 30,
  mrp: 30,
  discount: 0,
  rating: null,
  reviews: 0,
  rx: false,
  inStock: true,
  stock: 20,
};

describe("product card (storefront plan §8.6)", () => {
  it("says what Rx means to a screen reader", () => {
    render(<MedicineCard medicine={{ ...product, rx: true }} />);
    expect(screen.getByText("Prescription needed")).toBeTruthy();
  });

  it("gives the wishlist and stepper buttons 44 px targets with the product's name", () => {
    render(<MedicineCard medicine={product} cartQty={1} onToggleWish={() => undefined} onInc={() => undefined} onDec={() => undefined} />);
    const wish = screen.getByRole("button", { name: "Save Paracetamol 500 to wishlist" });
    expect(wish.className).toContain("w-11");
    expect(wish.className).toContain("h-11");
    expect(screen.getByRole("button", { name: "Decrease quantity" }).className).toContain("h-11");
  });

  it("offers Compare and Quick view only where a list asks for them", () => {
    const toggle = vi.fn();
    const quick = vi.fn();
    const { rerender } = render(<MedicineCard medicine={product} />);
    expect(screen.queryByRole("button", { name: /Compare/ })).toBeNull();
    rerender(<MedicineCard medicine={product} onToggleCompare={toggle} onQuickView={quick} />);
    fireEvent.click(screen.getByRole("button", { name: "Compare Paracetamol 500" }));
    fireEvent.click(screen.getByRole("button", { name: "Quick view of Paracetamol 500" }));
    expect(toggle).toHaveBeenCalledTimes(1);
    expect(quick).toHaveBeenCalledTimes(1);
    rerender(<MedicineCard medicine={product} compared onToggleCompare={toggle} />);
    expect(screen.getByRole("button", { name: "Remove Paracetamol 500 from compare" }).getAttribute("aria-pressed")).toBe("true");
  });

  it("names how available the product is", () => {
    render(<MedicineCard medicine={product} />);
    expect(screen.getByText("In stock")).toBeTruthy();
  });
});

describe("phone bottom bar (storefront plan §8.2)", () => {
  const store = { slug: "city-care" } as never;
  const theme = { primary: "#0a0", secondary: "#a00", onSecondary: "#fff" } as never;

  it("sends a guest's Orders and Account to sign in and back", () => {
    render(<StoreBottomBar store={store} theme={theme} cartCount={0} signedIn={false} current="home" />);
    const nav = screen.getByRole("navigation", { name: "Store shortcuts" });
    expect(nav).toBeTruthy();
    expect(screen.getByRole("link", { name: "Home" }).getAttribute("aria-current")).toBe("page");
    expect(screen.getByRole("link", { name: "Orders" }).getAttribute("href")).toBe(`/?view=auth&next=${encodeURIComponent("/account/orders")}`);
    expect(screen.getByRole("link", { name: "Account" }).getAttribute("href")).toBe(`/?view=auth&next=${encodeURIComponent("/city-care")}`);
  });

  it("counts the cart's items for a screen reader", () => {
    render(<StoreBottomBar store={store} theme={theme} cartCount={3} signedIn current={null} />);
    expect(screen.getByRole("link", { name: "Cart, 3 items" }).getAttribute("href")).toBe("/city-care/cart");
    expect(screen.getByRole("link", { name: "Orders" }).getAttribute("href")).toBe("/account/orders");
  });
});

describe("free delivery hint (storefront plan §8.7)", () => {
  const rule = { storeCode: "CITY", above: 500 };

  it("works out what is left from the store's own amount", () => {
    expect(amountToFreeDelivery(rule, 380)).toBe(120);
    expect(amountToFreeDelivery(rule, 500)).toBeNull();
    expect(amountToFreeDelivery(undefined, 10)).toBeNull();
    expect(amountToFreeDelivery({ storeCode: "CITY", above: 0 }, 10)).toBeNull();
  });

  it("says how much more makes delivery free, or that it is free", () => {
    const { rerender } = render(<FreeDeliveryHint rule={rule} subtotal={380} currency="INR" />);
    expect(screen.getByText(/more for free delivery\./).textContent).toContain("120");
    rerender(<FreeDeliveryHint rule={rule} subtotal={600} currency="INR" />);
    expect(screen.getByText("Delivery is free for this order.")).toBeTruthy();
  });
});

describe("failed cart change", () => {
  it("names the product", () => {
    expect(failedChangeMessage("Vitamin C", new Error("Only 2 left"))).toMatch(/^Vitamin C could not be updated\./);
  });
});

describe("search box extras (storefront plan §8.5)", () => {
  function Box({ extras, recent = [] }: { extras: SearchExtras; recent?: string[] }) {
    const [query, setQuery] = useState("");
    return (
      <StoreSearchBox
        storeCode="CITY"
        idPrefix="r2"
        label="Search medicines at City Care"
        placeholder="Search..."
        query={query}
        onQueryChange={setQuery}
        onSearch={() => undefined}
        recent={recent}
        extras={extras}
      />
    );
  }
  const show = (ui: React.ReactNode) =>
    render(<QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>{ui}</QueryClientProvider>);
  const extras = (onOpen = vi.fn()): SearchExtras => ({
    popular: ["Cough syrup", "ORS"],
    categories: [
      { name: "Vitamins", href: "/city-care/category/1" },
      { name: "Vitamin drops", href: "/city-care/category/2" },
    ],
    brands: [{ name: "Vitaco", href: "/city-care/search?brand=7" }],
    onOpen,
  });

  it("matches up to three names, accents aside", () => {
    const items = ["Crème", "Creme brulee", "Cream", "Créme", "Cremes"].map((name) => ({ name }));
    expect(nameMatches(items, "creme").map((item) => item.name)).toEqual(["Crème", "Creme brulee", "Créme"]);
    expect(nameMatches(items, " ")).toEqual([]);
  });

  it("offers the store's suggested terms before typing when there are no recent searches", () => {
    show(<Box extras={extras()} />);
    fireEvent.focus(screen.getByRole("combobox"));
    expect(screen.getByRole("group", { name: "Popular searches" })).toBeTruthy();
    expect(screen.getByRole("option", { name: "ORS" })).toBeTruthy();
  });

  it("keeps recent searches first when the shopper has some", () => {
    show(<Box extras={extras()} recent={["zinc"]} />);
    fireEvent.focus(screen.getByRole("combobox"));
    expect(screen.getByRole("group", { name: "Recent searches" })).toBeTruthy();
    expect(screen.queryByRole("group", { name: "Popular searches" })).toBeNull();
  });

  it("lists matching categories and brands and opens their pages", async () => {
    service.autocomplete.mockResolvedValue([]);
    const onOpen = vi.fn();
    show(<Box extras={extras(onOpen)} />);
    const box = screen.getByRole("combobox");
    fireEvent.focus(box);
    fireEvent.change(box, { target: { value: "vita" } });
    await act(async () => {
      await new Promise((resolve) => setTimeout(resolve, 350));
    });
    expect(screen.getByRole("group", { name: "Categories" })).toBeTruthy();
    expect(screen.getByRole("group", { name: "Brands" })).toBeTruthy();
    fireEvent.click(screen.getByRole("option", { name: "Vitaco" }));
    expect(onOpen).toHaveBeenCalledWith("/city-care/search?brand=7");
  });
});
