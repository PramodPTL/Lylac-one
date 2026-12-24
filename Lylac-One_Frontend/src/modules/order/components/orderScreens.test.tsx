import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import type { ReactNode } from "react";

const auth = vi.hoisted(() => ({ isAuthed: true }));
const orders = vi.hoisted(() => ({ listOrders: vi.fn(), getOrder: vi.fn() }));
vi.mock("@/modules/auth/hooks/useAuth", () => ({ useAuth: () => auth }));
vi.mock("@/services", () => ({ orderApi: orders }));

import { OrdersView } from "./OrdersView";
import { OrderTrackingView } from "./OrderTrackingView";

const show = (ui: ReactNode) =>
  render(<QueryClientProvider client={new QueryClient()}>{ui}</QueryClientProvider>);

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
  auth.isAuthed = true;
});

describe("My Orders", () => {
  it("asks a signed-out visitor to sign in without calling the API", () => {
    auth.isAuthed = false;
    show(<OrdersView onBack={() => {}} onOpenOrder={() => {}} />);
    expect(screen.getByText("Sign in to view your orders.")).toBeTruthy();
    expect(orders.listOrders).not.toHaveBeenCalled();
  });

  it("reports a server failure as a failure, not as being signed out", async () => {
    orders.listOrders.mockRejectedValue({ status: 500, message: "boom", isNetwork: false });
    show(<OrdersView onBack={() => {}} onOpenOrder={() => {}} />);
    expect(await screen.findByRole("button", { name: "Try again" })).toBeTruthy();
    expect(screen.queryByText("Sign in to view your orders.")).toBeNull();
    expect(screen.queryByText("No orders yet.")).toBeNull();
  });
});

const order = (id: number, storeCode = "CITYCARE") => ({
  id,
  invoice: id,
  status: "ORDERED",
  total: 30,
  date: null,
  items: 1,
  pharmacy: storeCode === "CITYCARE" ? "City Care" : "Green Leaf",
  storeCode,
  products: [],
  raw: {},
});

describe("My Orders paging and filters (Phase 4, 4.4)", () => {
  it("loads the next page on request", async () => {
    orders.listOrders
      .mockResolvedValueOnce({ total: 3, totalPages: 2, page: 0, orders: [order(1), order(2)] })
      .mockResolvedValueOnce({ total: 3, totalPages: 2, page: 1, orders: [order(3, "GREENLEAF")] });
    show(<OrdersView onBack={() => {}} onOpenOrder={() => {}} onFiltersChange={() => {}} />);
    expect(await screen.findByText("2 of 3 orders")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Load more orders" }));
    expect(await screen.findByText("3 of 3 orders")).toBeTruthy();
    expect(orders.listOrders).toHaveBeenLastCalledWith(expect.objectContaining({ page: 1, count: 20 }));
    expect(screen.queryByRole("button", { name: "Load more orders" })).toBeNull();
  });

  it("asks the API for the chosen status group and pharmacy", async () => {
    orders.listOrders.mockResolvedValue({ total: 0, totalPages: 0, page: 0, orders: [] });
    const onFiltersChange = vi.fn();
    show(
      <OrdersView
        onBack={() => {}}
        onOpenOrder={() => {}}
        filters={{ group: "cancelled", pharmacy: "GREENLEAF" }}
        onFiltersChange={onFiltersChange}
      />,
    );
    await waitFor(() =>
      expect(orders.listOrders).toHaveBeenCalledWith(
        expect.objectContaining({ status: "CANCELED,REFUNDED", pharmacy: "GREENLEAF", page: 0 }),
      ),
    );
    expect(await screen.findByText("No orders match these filters.")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Active" }));
    expect(onFiltersChange).toHaveBeenCalledWith({ group: "active", pharmacy: "GREENLEAF" });
  });
  it("keeps a second change made before the address has caught up with the first", async () => {
    orders.listOrders.mockResolvedValue({ total: 1, totalPages: 1, page: 0, orders: [order(1, "GREENLEAF")] });
    const onFiltersChange = vi.fn();
    // The filters prop only changes once the address has changed, which can be after the next click.
    show(
      <OrdersView
        onBack={() => {}}
        onOpenOrder={() => {}}
        filters={{ group: "cancelled", pharmacy: "" }}
        onFiltersChange={onFiltersChange}
      />,
    );
    const pharmacy = await screen.findByRole("combobox");
    fireEvent.click(screen.getByRole("button", { name: "All" }));
    fireEvent.change(pharmacy, { target: { value: "GREENLEAF" } });
    expect(onFiltersChange).toHaveBeenLastCalledWith({ group: "", pharmacy: "GREENLEAF" });
  });
});

describe("order details", () => {
  it("says an unknown order was not found", async () => {
    orders.getOrder.mockRejectedValue({ status: 404, message: "no", isNetwork: false });
    show(<OrderTrackingView orderId="9" onBack={() => {}} />);
    expect(await screen.findByText("We couldn't find this order.")).toBeTruthy();
  });
});
