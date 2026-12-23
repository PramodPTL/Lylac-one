import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";

const orders = vi.hoisted(() => ({ cancelOrder: vi.fn() }));
vi.mock("@/services", () => ({ orderApi: orders }));
vi.mock("sonner", () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

import { CancelOrderButton } from "./CancelOrderButton";

const show = (onChanged = vi.fn()) => {
  render(
    <QueryClientProvider client={new QueryClient()}>
      <CancelOrderButton allowed orderId={7} storeCode="CITYCARE" storeName="City Care" storePhone="+91 20 5550 1234" onChanged={onChanged} />
    </QueryClientProvider>,
  );
  return onChanged;
};

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
});

describe("cancel order (Phase 4, 4.3)", () => {
  it("asks first, then cancels with the optional reason and note", async () => {
    orders.cancelOrder.mockResolvedValue({ id: 7 });
    const onChanged = show();
    fireEvent.click(screen.getByRole("button", { name: "Cancel order" }));
    expect(screen.getByText(/City Care will not prepare it/)).toBeTruthy();
    expect(orders.cancelOrder).not.toHaveBeenCalled();
    fireEvent.click(screen.getByRole("radio", { name: "Another reason" }));
    fireEvent.change(screen.getByRole("textbox"), { target: { value: "Bought it at the counter" } });
    fireEvent.click(screen.getByRole("button", { name: "Cancel this order" }));
    await waitFor(() => expect(onChanged).toHaveBeenCalled());
    expect(orders.cancelOrder).toHaveBeenCalledWith(7, "CITYCARE", "OTHER", "Bought it at the counter");
  });

  it("cancels without a reason, since every reason is optional", async () => {
    orders.cancelOrder.mockResolvedValue({ id: 7 });
    show();
    fireEvent.click(screen.getByRole("button", { name: "Cancel order" }));
    fireEvent.click(screen.getByRole("button", { name: "Cancel this order" }));
    await waitFor(() => expect(orders.cancelOrder).toHaveBeenCalledWith(7, "CITYCARE", null, ""));
  });

  it("explains a refusal when the pharmacy already started, and offers its phone", async () => {
    orders.cancelOrder.mockRejectedValue({ status: 409, message: "Order 7 is PROCESSED and cannot move to CANCELED" });
    const onChanged = show();
    fireEvent.click(screen.getByRole("button", { name: "Cancel order" }));
    fireEvent.click(screen.getByRole("button", { name: "Cancel this order" }));
    expect(await screen.findByText(/City Care has already started this order/)).toBeTruthy();
    expect(screen.queryByText(/PROCESSED/)).toBeNull();
    expect(screen.getByRole("link", { name: "Call +91 20 5550 1234" }).getAttribute("href")).toBe("tel:+912055501234");
    expect(onChanged).toHaveBeenCalled();
    expect(orders.cancelOrder).toHaveBeenCalledTimes(1);
  });

  it("shows no button for an order that cannot be cancelled", () => {
    render(
      <QueryClientProvider client={new QueryClient()}>
        <CancelOrderButton allowed={false} orderId={7} storeCode="CITYCARE" storeName="City Care" onChanged={() => {}} />
      </QueryClientProvider>,
    );
    expect(screen.queryByRole("button", { name: "Cancel order" })).toBeNull();
  });
});
