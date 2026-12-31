import { afterEach, describe, expect, it, vi } from "vitest";
import { act, renderHook, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import type { ReactNode } from "react";

const service = vi.hoisted(() => ({ listSavedStores: vi.fn(), saveStore: vi.fn(), removeSavedStore: vi.fn() }));
const auth = vi.hoisted(() => ({ isAuthed: false }));
vi.mock("../services/savedStores.service", () => service);
vi.mock("@/modules/auth/hooks/useAuth", () => ({ useAuth: () => auth }));
vi.mock("@/lib/api", () => ({ isApiError: (e: unknown) => !!(e as { status?: number })?.status }));
vi.mock("sonner", () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

import { resetMoveGuard, SAVED_STORES_KEY, useSavedStores } from "./useSavedStores";

const wrapper = ({ children }: { children: ReactNode }) => (
  <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>{children}</QueryClientProvider>
);
const city = { code: "CITY", name: "City", slug: "city", city: "Pune", address: null, acceptingOrders: true };

afterEach(() => {
  vi.resetAllMocks();
  localStorage.clear();
  auth.isAuthed = false;
  resetMoveGuard();
});

describe("saved pharmacies on the device or the account", () => {
  it("signed out, stay on this device in the form the store pages already used", () => {
    localStorage.setItem(SAVED_STORES_KEY, JSON.stringify(["live-GREEN"]));
    const { result } = renderHook(() => useSavedStores(), { wrapper });
    expect(result.current.has("GREEN")).toBe(true);
    act(() => result.current.toggle(city));
    expect(result.current.codes).toEqual(["GREEN", "CITY"]);
    act(() => result.current.toggle({ code: "GREEN" }));
    expect(JSON.parse(localStorage.getItem(SAVED_STORES_KEY) ?? "")).toEqual(["live-CITY"]);
    expect(service.saveStore).not.toHaveBeenCalled();
  });

  it("move to the account once at sign-in, also when one of them is gone", async () => {
    localStorage.setItem(SAVED_STORES_KEY, JSON.stringify(["live-GONE", "live-CITY"]));
    auth.isAuthed = true;
    service.saveStore.mockImplementation((code: string) => (code === "GONE" ? Promise.reject({ status: 404 }) : Promise.resolve()));
    service.listSavedStores.mockResolvedValue([city]);
    const { result } = renderHook(() => useSavedStores(), { wrapper });
    await waitFor(() => expect(result.current.codes).toEqual(["CITY"]));
    await waitFor(() => expect(service.saveStore.mock.calls).toEqual([["GONE"], ["CITY"]]));
    renderHook(() => useSavedStores(), { wrapper });
    expect(service.saveStore).toHaveBeenCalledTimes(2);
  });

  it("show after the move, also when the account's list was asked for before it", async () => {
    localStorage.setItem(SAVED_STORES_KEY, JSON.stringify(["live-CITY"]));
    auth.isAuthed = true;
    let answerFirst: (stores: unknown[]) => void = () => {};
    service.listSavedStores.mockReturnValueOnce(new Promise((resolve) => (answerFirst = resolve))).mockResolvedValue([city]);
    service.saveStore.mockResolvedValue(undefined);
    const { result } = renderHook(() => useSavedStores(), { wrapper });
    await waitFor(() => expect(localStorage.getItem(SAVED_STORES_KEY) ?? "").not.toContain("CITY"));
    await act(async () => answerFirst([])); // the answer from before the move comes last
    await waitFor(() => expect(result.current.codes).toEqual(["CITY"]));
  });

  it("stay on the device when the account cannot be reached", async () => {
    localStorage.setItem(SAVED_STORES_KEY, JSON.stringify(["live-CITY"]));
    auth.isAuthed = true;
    service.saveStore.mockRejectedValue({ status: 503 });
    service.listSavedStores.mockResolvedValue([]);
    renderHook(() => useSavedStores(), { wrapper });
    await waitFor(() => expect(service.saveStore).toHaveBeenCalled());
    await act(async () => {});
    expect(JSON.parse(localStorage.getItem(SAVED_STORES_KEY) ?? "")).toEqual(["live-CITY"]);
  });

  it("signed in, a refused change goes back", async () => {
    auth.isAuthed = true;
    service.listSavedStores.mockResolvedValue([city]);
    service.removeSavedStore.mockRejectedValue({ status: 500 });
    const { result } = renderHook(() => useSavedStores(), { wrapper });
    await waitFor(() => expect(result.current.has("CITY")).toBe(true));
    act(() => result.current.toggle(city));
    await waitFor(() => expect(service.removeSavedStore).toHaveBeenCalledWith("CITY"));
    await waitFor(() => expect(result.current.has("CITY")).toBe(true));
  });
});
