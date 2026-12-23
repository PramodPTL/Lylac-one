import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";

const orders = vi.hoisted(() => ({ listOrders: vi.fn() }));
const medicine = vi.hoisted(() => ({ getProduct: vi.fn() }));
vi.mock("@/services", () => ({ orderApi: orders }));
vi.mock("@/modules/medicine/services/medicine.service", () => medicine);
// The dashboard is for signed-in customers, whose wishlist is on the account (ADR 0042).
const wishlist = vi.hoisted(() => ({ refs: [] as { id: number; storeCode: string }[], account: true }));
vi.mock("@/modules/saved/hooks/useAccountLists", () => ({ useWishlist: () => wishlist }));

import { AccountDashboard, defaultAddressLines } from "./AccountDashboard";

const profile = {
  firstName: "Asha",
  lastName: "Rao",
  emailAddress: "asha@example.test",
  billing: { firstName: "Asha", lastName: "Rao", address: "12 MG Road", city: "Pune", postalCode: "411001", phone: "9876543210" },
  delivery: null,
};

const show = (navigate = vi.fn()) => {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <AccountDashboard profile={profile as never} onNavigate={navigate} />
    </QueryClientProvider>,
  );
  return navigate;
};

afterEach(() => {
  wishlist.refs = [];
  cleanup();
  vi.resetAllMocks();
  localStorage.clear();
});

describe("account dashboard (Phase 3, 3.1 to 3.4)", () => {
  it("shows the order total and the latest orders, each opening at its own pharmacy", async () => {
    orders.listOrders.mockResolvedValue({
      total: 7,
      totalPages: 3,
      page: 0,
      orders: [{ id: 41, status: "ORDERED", total: 30, date: "2026-12-22T10:00:00Z", items: 1, pharmacy: "City Care", storeCode: "CITYCARE", products: [], raw: {} }],
    });
    const navigate = show();
    expect(await screen.findByText("7 orders in all")).toBeTruthy();
    expect(orders.listOrders).toHaveBeenCalledWith({ page: 0, count: 3 });
    fireEvent.click(screen.getByRole("button", { name: /#41/ }));
    expect(navigate).toHaveBeenCalledWith("tracking", "41", { store: "CITYCARE" });
    fireEvent.click(screen.getByRole("button", { name: "View all orders" }));
    expect(navigate).toHaveBeenCalledWith("orders");
  });

  it("keeps the other cards when the orders fail, and offers a retry", async () => {
    orders.listOrders.mockRejectedValue({ status: 500 });
    show();
    expect(await screen.findByRole("button", { name: "Try again" })).toBeTruthy();
    expect(screen.getByText("12 MG Road")).toBeTruthy();
    expect(screen.getByText("Nothing saved yet.")).toBeTruthy();
    expect(screen.getByText("asha@example.test")).toBeTruthy();
  });

  it("says so when there are no orders and no saved products", async () => {
    orders.listOrders.mockResolvedValue({ total: 0, totalPages: 0, page: 0, orders: [] });
    show();
    expect(await screen.findByText("No orders yet.")).toBeTruthy();
    expect(screen.queryByRole("button", { name: "View all orders" })).toBeNull();
    expect(screen.queryByRole("button", { name: "View wishlist" })).toBeNull();
  });

  it("lists the account wishlist with its products", async () => {
    wishlist.refs = [{ id: 101, storeCode: "CITYCARE" }];
    orders.listOrders.mockResolvedValue({ total: 0, totalPages: 0, page: 0, orders: [] });
    medicine.getProduct.mockResolvedValue({ id: 101, name: "Paracetamol 500 mg tablets" });
    show();
    expect(await screen.findByText("Paracetamol 500 mg tablets")).toBeTruthy();
    expect(screen.getByText("1 saved product on your account")).toBeTruthy();
    expect(medicine.getProduct).toHaveBeenCalledWith(101, "CITYCARE");
  });

  it("takes the delivery address, else the billing address, else none", () => {
    expect(defaultAddressLines({ billing: { address: "1 A Road", city: "Pune" }, delivery: { address: "2 B Road", city: "Mumbai" } } as never)[0]).toBe("2 B Road");
    expect(defaultAddressLines({ billing: { address: "1 A Road", city: "Pune" } } as never)[0]).toBe("1 A Road");
    expect(defaultAddressLines({ billing: { firstName: "Asha" } } as never)).toEqual([]);
    expect(defaultAddressLines(null)).toEqual([]);
  });
});
