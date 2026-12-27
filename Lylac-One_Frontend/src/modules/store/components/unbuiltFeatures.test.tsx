import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";

vi.mock("next/navigation", () => ({ useRouter: () => ({ refresh: vi.fn() }) }));
vi.mock("@/modules/auth/hooks/useAuth", () => ({ useAuth: () => ({ logout: vi.fn() }) }));
vi.mock("@/modules/customer/components/AccountForms", () => ({
  AccountSummary: () => null, ChangePasswordForm: () => null, DeleteAccountCard: () => null, PersonalInfoForm: () => null,
}));

import { SettingsView } from "@/modules/customer/components/SettingsView";
import { StoreSearchResults } from "./StoreOverlays";
import { StoreHeader } from "./StoreHeader";

afterEach(() => {
  cleanup();
  vi.unstubAllEnvs();
});

// Screens and buttons with nothing behind them stay hidden (plan module 7.1).
describe("features with no backend", () => {
  it("lists only the settings that work", () => {
    render(<SettingsView onBack={() => {}} theme="light" setTheme={() => {}} />);
    expect(screen.getByText("Change Password")).toBeTruthy();
    expect(screen.queryByText("Connected Devices")).toBeNull();
    expect(screen.queryByText("Security Settings")).toBeNull();
    cleanup();
    vi.stubEnv("NEXT_PUBLIC_SHOW_PREVIEW_SCREENS", "true");
    render(<SettingsView onBack={() => {}} theme="light" setTheme={() => {}} />);
    expect(screen.getByText("Connected Devices")).toBeTruthy();
  });

  it("does not promise a notification nothing records", () => {
    const store = { name: "City Care" } as Parameters<typeof StoreSearchResults>[0]["store"];
    const theme = {} as Parameters<typeof StoreSearchResults>[0]["theme"];
    render(
      <StoreSearchResults query="zzz" results={[]} store={store} theme={theme} cartQty={() => 0} onAddToCart={() => {}}
        onOpenMedicine={() => {}} wishlist={[]} onToggleWishlist={() => {}} onClear={() => {}} onSearchAll={() => {}} onNotify={() => {}} />,
    );
    expect(screen.getByRole("button", { name: "Search all pharmacies" })).toBeTruthy();
    expect(screen.queryByRole("button", { name: "Notify me" })).toBeNull();
  });

  it("has no menu link to prescription upload", () => {
    type Props = Parameters<typeof StoreHeader>[0];
    // The header's search box asks the store for suggestions through React Query.
    render(
      <QueryClientProvider client={new QueryClient()}>
      <StoreHeader store={{ name: "City Care", slug: "city-care", code: "CITYCARE" } as Props["store"]} brand={{} as Props["brand"]}
        theme={{} as Props["theme"]} query="" onQueryChange={() => {}} cartCount={0} saved={false} onToggleSave={() => {}}
        onToggleTheme={() => {}} darkTheme="light" onOpenCart={() => {}} onMarketplace={() => {}} onScroll={() => {}} />
      </QueryClientProvider>,
    );
    expect(screen.getByRole("button", { name: "Medicines" })).toBeTruthy();
    expect(screen.queryByRole("button", { name: "Prescription Upload" })).toBeNull();
  });
});
