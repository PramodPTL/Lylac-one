import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { MedicineCard, type CardProduct } from "./Cards";

afterEach(cleanup);

const base: CardProduct = {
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
  stock: 2,
};

describe("product card quick add (Phase 1, 1.4)", () => {
  it("cannot add an out-of-stock product", () => {
    const onAdd = vi.fn();
    render(<MedicineCard medicine={{ ...base, inStock: false, stock: 0 }} onAdd={onAdd} />);
    const button = screen.getByRole("button", { name: "Out of stock" }) as HTMLButtonElement;
    expect(button.disabled).toBe(true);
    expect(screen.queryByRole("button", { name: "ADD" })).toBeNull();
  });

  it("adds a product in stock", () => {
    const onAdd = vi.fn();
    render(<MedicineCard medicine={base} onAdd={onAdd} />);
    fireEvent.click(screen.getByRole("button", { name: "ADD" }));
    expect(onAdd).toHaveBeenCalledTimes(1);
  });

  it("stops the stepper at the stock", () => {
    const onInc = vi.fn();
    render(<MedicineCard medicine={base} cartQty={2} onInc={onInc} />);
    const plus = screen.getByRole("button", { name: /Increase quantity/ }) as HTMLButtonElement;
    expect(plus.disabled).toBe(true);
    expect(plus.getAttribute("aria-label")).toContain("no more in stock");
  });

  it("keeps the stepper open below the stock or with no stock count", () => {
    render(<MedicineCard medicine={{ ...base, stock: null }} cartQty={7} onInc={vi.fn()} />);
    expect((screen.getByRole("button", { name: "Increase quantity" }) as HTMLButtonElement).disabled).toBe(false);
  });
});
