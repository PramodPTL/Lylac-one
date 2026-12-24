import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";

const router = vi.hoisted(() => ({ push: vi.fn() }));
const service = vi.hoisted(() => ({ listProducts: vi.fn() }));
const reorderMock = vi.hoisted(() => vi.fn());
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("@/modules/medicine/services/medicine.service", () => service);
vi.mock("@/modules/cart/hooks/useCart", () => ({ cart: {} }));
vi.mock("sonner", () => ({ toast: { success: vi.fn(), error: vi.fn() } }));
vi.mock("../lib/reorder", async (original) => ({
  ...(await original<typeof import("../lib/reorder")>()),
  reorder: reorderMock,
}));

import { ReorderButton } from "./ReorderButton";

const product = (sku: string, price: number, stock: number | null, rx = false) => ({
  sku,
  name: sku,
  price,
  inStock: stock !== 0,
  stock,
  rx,
});

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
});

describe("Order these again (Phase 4, 4.1)", () => {
  it("shows what changed and adds only the available lines", async () => {
    service.listProducts.mockImplementation(async ({ sku }: { sku: string }) => ({
      products:
        sku === "PARA"
          ? [product("PARA", 35, 50)]
          : sku === "ZINC"
            ? [product("ZINC", 80, 0)]
            : sku === "AMOX"
              ? [product("AMOX", 120, 1, true)]
              : [],
      total: 1,
    }));
    reorderMock.mockResolvedValue({ added: [{}, {}], failed: [] });
    render(
      <ReorderButton
        storeCode="CITYCARE"
        storeName="City Care"
        lines={[
          { sku: "PARA", name: "Paracetamol", quantity: 2, price: "₹30.00" },
          { sku: "ZINC", name: "Zinc", quantity: 1, price: "₹80.00" },
          { sku: "AMOX", name: "Amoxicillin", quantity: 3, price: "₹120.00" },
          { sku: "GONE", name: "Old syrup", quantity: 1, price: "₹50.00" },
        ]}
      />,
    );
    fireEvent.click(screen.getByRole("button", { name: /Order these again/ }));
    expect(await screen.findByText("Was ₹30.00, now ₹35.00")).toBeTruthy();
    expect(screen.getByText("Out of stock")).toBeTruthy();
    expect(screen.getByText("No longer sold here")).toBeTruthy();
    expect(screen.getByText(/You ordered 3; 1 can be added/)).toBeTruthy();
    expect(screen.getByText(/Prescription medicine/)).toBeTruthy();
    expect(service.listProducts).toHaveBeenCalledWith(expect.objectContaining({ store: "CITYCARE", sku: "PARA" }));
    expect(reorderMock).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole("button", { name: "Add 2 available items to cart" }));
    await waitFor(() => expect(router.push).toHaveBeenCalledWith("/cart"));
    expect(reorderMock).toHaveBeenCalledWith(
      {},
      { code: "CITYCARE", name: "City Care" },
      [
        { sku: "PARA", name: "Paracetamol", quantity: 2 },
        { sku: "AMOX", name: "Amoxicillin", quantity: 1 },
      ],
    );
  });

  it("is disabled when the pharmacy is not accepting orders", () => {
    render(<ReorderButton storeCode="CITYCARE" storeName="City Care" lines={[]} acceptingOrders={false} />);
    expect((screen.getByRole("button", { name: /Order these again/ }) as HTMLButtonElement).disabled).toBe(true);
    expect(screen.getByText("City Care is not accepting orders right now.")).toBeTruthy();
    expect(service.listProducts).not.toHaveBeenCalled();
  });

  it("says nothing can be added when every line is unavailable", async () => {
    service.listProducts.mockResolvedValue({ products: [], total: 0 });
    render(<ReorderButton storeCode="CITYCARE" storeName="City Care" lines={[{ sku: "GONE", name: "Old syrup", quantity: 1 }]} />);
    fireEvent.click(screen.getByRole("button", { name: /Order these again/ }));
    const button = (await screen.findByRole("button", { name: "Nothing can be added" })) as HTMLButtonElement;
    expect(button.disabled).toBe(true);
  });
});
