import type { ReactNode } from "react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { act, cleanup, renderHook, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";

const auth = vi.hoisted(() => ({ token: null as string | null }));
vi.mock("@/modules/auth/hooks/useAuth", () => ({ useAuth: () => auth }));
const service = vi.hoisted(() => ({ getShopCards: vi.fn(), listShopHistory: vi.fn(), trackInteraction: vi.fn() }));
vi.mock("../services/shopHistory.service", () => service);

import { clear, getSnapshot, parseGuestHistory, record } from "../lib/guestHistory";
import { useRecentShops } from "./useRecentShops";

const card = (storeCode: string, storeId: number) => ({
  storeCode, storeId, storeName: `${storeCode} pharmacy`, slug: storeCode.toLowerCase(), logo: null, status: "ACTIVE",
});
const stored = () => parseGuestHistory(getSnapshot(), Date.now()).map((entry) => entry.storeCode);
const names = (shops: { storeName?: string | null }[]) => shops.map((shop) => shop.storeName);

let client: QueryClient;
const wrapper = ({ children }: { children: ReactNode }) => (
  <QueryClientProvider client={client}>{children}</QueryClientProvider>
);
const show = (page = 0) => renderHook(() => useRecentShops(page), { wrapper });
const minutesAgo = (minutes: number) => Date.now() - minutes * 60_000;

beforeEach(() => {
  localStorage.clear();
  auth.token = null;
  vi.clearAllMocks();
  client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
});
afterEach(cleanup);

describe("a guest's recent shops", () => {
  it("merges times by code and sorts newest first, whatever order the server answers in", async () => {
    record("OLD", "PRODUCT_VIEW", minutesAgo(30));
    record("NEW", "PRODUCT_VIEW", minutesAgo(10));
    service.getShopCards.mockResolvedValue([card("OLD", 1), card("NEW", 2)]);
    const { result } = show();
    await waitFor(() => expect(result.current.shops).toHaveLength(2));
    expect(names(result.current.shops)).toEqual(["NEW pharmacy", "OLD pharmacy"]);
    expect(service.getShopCards).toHaveBeenCalledWith(["NEW", "OLD"]);

    // A new interaction in this tab re-sorts without a reload or another request.
    act(() => record("OLD", "ADD_TO_CART"));
    expect(names(result.current.shops)).toEqual(["OLD pharmacy", "NEW pharmacy"]);
    expect(service.getShopCards).toHaveBeenCalledTimes(1);
  });

  it("forgets a shop the server leaves out, unless it was used while asking", async () => {
    record("KEPT", "PRODUCT_VIEW", minutesAgo(30));
    record("HIDDEN", "PRODUCT_VIEW", minutesAgo(20));
    record("BUSY", "PRODUCT_VIEW", minutesAgo(10));
    service.getShopCards.mockImplementationOnce(async () => {
      record("BUSY", "ADD_TO_CART", Date.now() + 1000);
      return [card("KEPT", 1)];
    });
    service.getShopCards.mockResolvedValue([card("KEPT", 1), card("BUSY", 3)]);
    show();
    await waitFor(() => expect(stored()).toEqual(["BUSY", "KEPT"]));
  });

  it("keeps everything when the request fails", async () => {
    record("A", "PRODUCT_VIEW", minutesAgo(10));
    service.getShopCards.mockRejectedValue({ status: 500 });
    const { result } = show();
    await waitFor(() => expect(result.current.isError).toBe(true));
    expect(stored()).toEqual(["A"]);
  });

  it("is empty at once after the history is cleared, and asks for nothing without codes", async () => {
    record("A", "PRODUCT_VIEW", minutesAgo(10));
    service.getShopCards.mockResolvedValue([card("A", 1)]);
    const { result } = show();
    await waitFor(() => expect(result.current.shops).toHaveLength(1));
    act(() => clear());
    expect(result.current.shops).toEqual([]);
    expect(result.current.isLoading).toBe(false);
    expect(service.getShopCards).toHaveBeenCalledTimes(1);
  });

  it("pages the merged cards five at a time", async () => {
    const codes = ["A", "B", "C", "D", "E", "F"];
    codes.forEach((code, index) => record(code, "PRODUCT_VIEW", minutesAgo(60 - index)));
    service.getShopCards.mockResolvedValue(codes.map((code, index) => card(code, index + 1)));
    const { result } = show(1);
    await waitFor(() => expect(result.current.shops).toHaveLength(1));
    expect(result.current.totalPages).toBe(2);
    expect(names(result.current.shops)).toEqual(["A pharmacy"]);
  });
});

describe("a signed-in customer's recent shops", () => {
  it("shows the account's history only and leaves the device's untouched", async () => {
    record("GUEST", "PRODUCT_VIEW", minutesAgo(10));
    const before = getSnapshot();
    auth.token = "token";
    service.listShopHistory.mockResolvedValue({
      items: [{ storeId: 7, storeName: "Account pharmacy", status: "ACTIVE", lastInteractionAt: "2026-12-20T10:00:00Z" }],
      totalPages: 1,
    });
    const view = show();
    await waitFor(() => expect(names(view.result.current.shops)).toEqual(["Account pharmacy"]));
    expect(service.listShopHistory).toHaveBeenCalledWith(0, 5);
    expect(service.getShopCards).not.toHaveBeenCalled();
    expect(getSnapshot()).toBe(before);

    // Signing out brings the device's history back.
    auth.token = null;
    service.getShopCards.mockResolvedValue([card("GUEST", 1)]);
    view.rerender();
    await waitFor(() => expect(names(view.result.current.shops)).toEqual(["GUEST pharmacy"]));
  });
});
