import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";

const nav = vi.hoisted(() => ({ path: "/city-care" }));
vi.mock("next/navigation", () => ({ usePathname: () => nav.path, useRouter: () => ({ push: vi.fn() }) }));
vi.mock("@/modules/medicine/services/medicine.service", () => ({
  listProducts: vi.fn(async () => ({ products: [], total: 0 })),
  listManufacturers: vi.fn(async () => []),
}));
vi.mock("@/modules/auth/hooks/useAuth", () => ({ useAuth: () => ({ isAuthed: false }) }));
vi.mock("@/shared/hooks/useCatalog", () => ({ useCategories: () => ({ data: [] }) }));
vi.mock("./StoreMiniCart", () => ({ StoreMiniCart: () => null }));
vi.mock("../hooks/useStoreCart", () => ({ useStoreCart: () => ({ cartCount: 0, cartQty: () => 0, addToCart: vi.fn() }) }));
vi.mock("@/modules/offers/hooks/useOffers", () => ({
  useStoreOffers: () => ({ enabled: false, offers: [], loading: false, error: false }),
  useStorefrontFeatures: () => ({ offers: false, reviews: false, articles: false, analytics: false }),
}));
vi.mock("@/modules/saved/hooks/useAccountLists", () => ({ useWishlist: () => ({ refs: [], account: false, loading: false, toggle: vi.fn(), remove: vi.fn() }) }));
vi.mock("../lib/storeExperience", () => ({
  buildStoreExperience: () => ({ store: { id: "live-CITY", code: "CITY", slug: "city-care", name: "City Care" }, brand: { theme: { background: "#FFFFFF", text: "#134E4A", panel: "#ECFEFF" } }, details: {} }),
}));
vi.mock("./StoreHeader", () => ({
  StoreHeader: ({ query, onQueryChange }: { query: string; onQueryChange: (q: string) => void }) => (
    <input aria-label="search" value={query} onChange={(e) => onQueryChange(e.target.value)} />
  ),
}));
vi.mock("./StoreOverlays", () => ({
  StoreSearchResults: () => <p>results</p>,
  StoreFloatingActions: () => null,
  StoreBottomBar: () => null,
}));

import { StoreShell, useStoreShell } from "./StoreShell";
import type { StoreWithConfiguration } from "../services/store.service";

afterEach(cleanup);

describe("header search", () => {
  it("closes when the shopper goes to another page, so that page shows", () => {
    const client = new QueryClient();
    const ui = () => (
      <QueryClientProvider client={client}>
        <StoreShell store={{} as StoreWithConfiguration}>
          <p>page</p>
        </StoreShell>
      </QueryClientProvider>
    );
    const view = render(ui());
    fireEvent.change(screen.getByLabelText("search"), { target: { value: "para" } });
    expect(screen.queryByText("page")).toBeNull();
    nav.path = "/city-care/cart";
    view.rerender(ui());
    expect(screen.getByText("page")).toBeTruthy();
    expect(screen.queryByText("results")).toBeNull();
  });
});

describe("dark mode", () => {
  afterEach(() => {
    localStorage.clear();
    document.documentElement.classList.remove("dark");
  });

  const Box = () => <p style={{ background: useStoreShell().theme.panel }}>box</p>;
  const open = () => {
    const { container } = render(
      <QueryClientProvider client={new QueryClient()}>
        <StoreShell store={{} as StoreWithConfiguration}>
          <Box />
        </StoreShell>
      </QueryClientProvider>,
    );
    return container.querySelector<HTMLElement>(".storefront-theme")!;
  };

  it("keeps the store's own background and text in light mode", () => {
    const page = open();
    expect([page.style.backgroundColor, page.style.color]).toEqual(["rgb(255, 255, 255)", "rgb(19, 78, 74)"]);
  });

  it("follows the dark colours, not the store's light ones", async () => {
    localStorage.setItem("lylac-theme", JSON.stringify("dark"));
    const page = open();
    await waitFor(() => expect(page.style.getPropertyValue("--pf-surface")).toBe("hsl(var(--background))"));
    expect([page.style.backgroundColor, page.style.color]).toEqual(["hsl(var(--background))", "hsl(var(--foreground))"]);
    expect(screen.getByText("box").style.background).toBe("hsl(var(--accent))");
  });
});
