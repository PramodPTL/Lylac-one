import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen } from "@testing-library/react";

vi.mock("@/modules/saved/hooks/useSavedProducts", () => ({
  useSavedProducts: () => ({ products: [{ id: 7, name: "ORS", storeCode: "GREEN" }], missing: [], loading: false, failed: false, retry: vi.fn() }),
}));
vi.mock("@/modules/store/components/Cards", () => ({
  MedicineCard: ({ medicine, onClick }: { medicine: { name: string }; onClick: () => void }) => (
    <button onClick={onClick}>{medicine.name}</button>
  ),
}));

import { RecentlyViewedView, WishlistView } from "./SavedItemsViews";

afterEach(cleanup);

describe("opening a saved product", () => {
  it("names the pharmacy it came from, so it is read from that pharmacy", () => {
    const open = vi.fn();
    const common = { onBack: () => {}, addToCart: () => {}, cart: [], onOpenMedicine: open };
    render(<WishlistView {...common} wishlist={[]} removeFromWishlist={() => {}} />);
    fireEvent.click(screen.getByRole("button", { name: "ORS" }));
    cleanup();
    render(<RecentlyViewedView {...common} recentRefs={[]} />);
    fireEvent.click(screen.getByRole("button", { name: "ORS" }));
    expect(open.mock.calls).toEqual([[7, "GREEN"], [7, "GREEN"]]);
  });
});
