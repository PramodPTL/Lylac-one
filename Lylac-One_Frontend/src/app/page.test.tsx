import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen } from "@testing-library/react";

const nav = vi.hoisted(() => ({ push: vi.fn(), query: "" }));
vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: nav.push, replace: vi.fn(), back: vi.fn() }),
  usePathname: () => "/",
  // a new object each time, as after a navigation
  useSearchParams: () => new URLSearchParams(nav.query),
}));
vi.mock("@/modules/auth/hooks/useAuth", () => ({ useAuth: () => ({ isAuthed: false }) }));
vi.mock("@/modules/saved/hooks/useAccountLists", () => ({ useWishlist: () => ({ refs: [] }) }));
vi.mock("@/modules/store/components/AppShell", () => ({ Navbar: () => null, BottomNav: () => null, Footer: () => null }));
vi.mock("@/modules/brand/components/SiteStrip", () => ({ SiteStrip: () => null }));
vi.mock("@/modules/marketplace/components/HomeView", () => ({
  HomeView: ({ onOpenStore }: { onOpenStore: (slug: string) => void }) => (
    <button onClick={() => onOpenStore("City-Care")}>open store</button>
  ),
}));
vi.mock("@/modules/medicine/components/MedicineDetailView", () => ({
  MedicineDetailView: ({ medicineId, storeCode }: { medicineId: string; storeCode?: string }) => (
    <p>{`medicine ${medicineId} of ${storeCode}`}</p>
  ),
}));

import App from "./page";

afterEach(() => {
  cleanup();
  nav.push.mockClear();
  nav.query = "";
});

describe("the marketplace app", () => {
  it("opens a pharmacy at its own address name", () => {
    render(<App />);
    fireEvent.click(screen.getByRole("button", { name: "open store" }));
    expect(nav.push.mock.calls).toEqual([["/city-care"]]);
  });

  it("shows the screen in the address, and the next one when it changes", async () => {
    nav.query = "view=medicine&id=5&from=city";
    const view = render(<App />);
    expect(screen.getByText("medicine 5 of CITY")).toBeTruthy();
    nav.query = "view=medicine&id=6";
    view.rerender(<App />);
    expect(await screen.findByText("medicine 6 of undefined")).toBeTruthy();
  });
});
