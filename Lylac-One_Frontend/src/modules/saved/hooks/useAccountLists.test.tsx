import { afterEach, describe, expect, it, vi } from "vitest";
import { act, renderHook, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import type { ReactNode } from "react";

const service = vi.hoisted(() => ({
  SAVED_LIST_MAX: 100,
  listSaved: vi.fn(),
  saveProduct: vi.fn(),
  removeSaved: vi.fn(),
  importSaved: vi.fn(),
}));
const auth = vi.hoisted(() => ({ isAuthed: false }));
vi.mock("../services/savedProducts.service", () => service);
vi.mock("@/modules/auth/hooks/useAuth", () => ({ useAuth: () => auth }));
vi.mock("@/lib/api", () => ({ STORE_CODE: "DEFAULT", isApiError: (e: unknown) => !!(e as { status?: number })?.status }));
vi.mock("sonner", () => ({ toast: { success: vi.fn(), error: vi.fn(), info: vi.fn() } }));

import { importDeviceLists, resetImportGuard, useSavedForLater, useWishlist } from "./useAccountLists";

const wrapper = ({ children }: { children: ReactNode }) => (
  <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>{children}</QueryClientProvider>
);

afterEach(() => {
  vi.resetAllMocks();
  localStorage.clear();
  auth.isAuthed = false;
  resetImportGuard();
});

describe("saved lists on the device or the account (ADR 0042)", () => {
  it("signed out, keeps the wishlist on this device", () => {
    const { result } = renderHook(() => useWishlist(), { wrapper });
    act(() => result.current.toggle({ id: 5, storeCode: "CITYCARE" }));
    expect(result.current.refs).toEqual([{ id: 5, storeCode: "CITYCARE" }]);
    expect(result.current.account).toBe(false);
    act(() => result.current.toggle({ id: 5, storeCode: "CITYCARE" }));
    expect(result.current.refs).toEqual([]);
    expect(service.saveProduct).not.toHaveBeenCalled();
  });

  it("signed in, reads and changes the account list, saving at the product's own store", async () => {
    auth.isAuthed = true;
    service.importSaved.mockResolvedValue({ added: 0, alreadySaved: 0, skipped: 0 });
    service.listSaved.mockResolvedValue([{ productId: 7, storeCode: "GREEN", list: "WISHLIST", quantity: 1, available: true }]);
    service.saveProduct.mockResolvedValue(undefined);
    service.removeSaved.mockResolvedValue(undefined);
    const { result } = renderHook(() => useWishlist(), { wrapper });
    await waitFor(() => expect(result.current.refs).toEqual([{ id: 7, storeCode: "GREEN" }]));
    act(() => result.current.toggle({ id: 9, storeCode: "CITYCARE" }));
    await waitFor(() => expect(service.saveProduct).toHaveBeenCalledWith("WISHLIST", 9, "CITYCARE"));
    act(() => result.current.remove(7));
    await waitFor(() => expect(service.removeSaved).toHaveBeenCalledWith("WISHLIST", 7));
  });

  it("imports the device lists once at sign-in and clears them", async () => {
    localStorage.setItem("lylac-wishlist", JSON.stringify([{ id: 1, storeCode: "CITYCARE" }, 2]));
    localStorage.setItem("lylac-saved-for-later", JSON.stringify([{ id: 3, storeCode: "GREEN", quantity: 2 }]));
    service.importSaved.mockResolvedValue({ added: 1, alreadySaved: 0, skipped: 0 });
    await expect(importDeviceLists()).resolves.toEqual({ added: 2 });
    expect(service.importSaved).toHaveBeenCalledWith("WISHLIST", [
      { productId: 1, storeCode: "CITYCARE" },
      { productId: 2, storeCode: "DEFAULT" },
    ]);
    expect(service.importSaved).toHaveBeenCalledWith("SAVED_FOR_LATER", [{ productId: 3, storeCode: "GREEN", quantity: 2 }]);
    expect(localStorage.getItem("lylac-wishlist")).toBeNull();
    expect(localStorage.getItem("lylac-saved-for-later")).toBeNull();
  });

  it("keeps the device lists when the import fails", async () => {
    localStorage.setItem("lylac-wishlist", JSON.stringify([{ id: 1, storeCode: "CITYCARE" }]));
    service.importSaved.mockRejectedValue({ status: 500 });
    await expect(importDeviceLists()).rejects.toBeTruthy();
    expect(localStorage.getItem("lylac-wishlist")).not.toBeNull();
  });

  it("signed in, saves a cart line for later with its quantity and reports a full list", async () => {
    auth.isAuthed = true;
    service.importSaved.mockResolvedValue({ added: 0, alreadySaved: 0, skipped: 0 });
    service.listSaved.mockResolvedValue([]);
    service.saveProduct.mockRejectedValueOnce({ status: 409 });
    const { result } = renderHook(() => useSavedForLater(), { wrapper });
    await expect(result.current.save({ id: 4, storeCode: "GREEN", quantity: 3 })).rejects.toThrow(/up to 100/);
    expect(service.saveProduct).toHaveBeenCalledWith("SAVED_FOR_LATER", 4, "GREEN", 3);
  });
});
