import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, render, screen } from "@testing-library/react";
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

describe("order details", () => {
  it("says an unknown order was not found", async () => {
    orders.getOrder.mockRejectedValue({ status: 404, message: "no", isNetwork: false });
    show(<OrderTrackingView orderId="9" onBack={() => {}} />);
    expect(await screen.findByText("We couldn't find this order.")).toBeTruthy();
  });
});
