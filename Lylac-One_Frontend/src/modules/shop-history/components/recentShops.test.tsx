import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen } from "@testing-library/react";

const history = vi.hoisted(() => ({ useRecentShops: vi.fn() }));
vi.mock("../hooks/useRecentShops", () => history);

import { RecentShopsSection } from "./RecentShopsSection";
import { RecentShopsView } from "./RecentShopsView";

const shop = (storeId: number, status = "ACTIVE") => ({
  storeId, storeName: `Shop ${storeId}`, slug: `shop-${storeId}`, logo: null, status,
  lastInteractionAt: "2026-12-20T10:00:00Z",
});
const answer = (value: object) => ({ shops: [], totalPages: 0, isLoading: false, isError: false, refetch: vi.fn(), ...value });

beforeEach(() => history.useRecentShops.mockReset());
afterEach(cleanup);

describe("home section", () => {
  it("shows the shops, and does not open an unavailable one", () => {
    history.useRecentShops.mockReturnValue(
      answer({ shops: [shop(1), shop(2, "UNAVAILABLE"), shop(3, "NOT_ACCEPTING_ORDERS")], totalPages: 1 }),
    );
    const onOpenStore = vi.fn();
    render(<RecentShopsSection onOpenStore={onOpenStore} onSeeAll={() => {}} />);
    fireEvent.click(screen.getByRole("button", { name: /Shop 1/ }));
    fireEvent.click(screen.getByRole("button", { name: /Shop 2.*Unavailable/ }));
    fireEvent.click(screen.getByRole("button", { name: /Shop 3.*Not accepting orders/ }));
    expect(onOpenStore.mock.calls).toEqual([["shop-1"], ["shop-3"]]);
  });

  it("is hidden when there is no history", () => {
    history.useRecentShops.mockReturnValue(answer({}));
    const { container } = render(<RecentShopsSection onOpenStore={() => {}} onSeeAll={() => {}} />);
    expect(container.innerHTML).toBe("");
  });

  it("offers a retry after a failure", () => {
    const refetch = vi.fn();
    history.useRecentShops.mockReturnValue(answer({ isError: true, refetch }));
    render(<RecentShopsSection onOpenStore={() => {}} onSeeAll={() => {}} />);
    fireEvent.click(screen.getByRole("button", { name: "Retry" }));
    expect(refetch).toHaveBeenCalled();
  });
});

describe("view all", () => {
  it("pages from 0 with Next and Previous from totalPages", () => {
    history.useRecentShops.mockImplementation((page: number) => answer({ shops: [shop(page + 1)], totalPages: 2 }));
    render(<RecentShopsView onBack={() => {}} onOpenStore={() => {}} />);
    expect(history.useRecentShops).toHaveBeenLastCalledWith(0);
    expect(screen.getByRole("button", { name: "Previous" })).toHaveProperty("disabled", true);
    fireEvent.click(screen.getByRole("button", { name: "Next" }));
    expect(history.useRecentShops).toHaveBeenLastCalledWith(1);
    expect(screen.getByRole("button", { name: "Next" })).toHaveProperty("disabled", true);
    expect(screen.getByText("Page 2 of 2")).toBeTruthy();
  });

  it("moves back when the history shrinks below the page", () => {
    let totalPages = 2;
    history.useRecentShops.mockImplementation((page: number) =>
      answer({ shops: page < totalPages ? [shop(page + 1)] : [], totalPages }),
    );
    const view = render(<RecentShopsView onBack={() => {}} onOpenStore={() => {}} />);
    fireEvent.click(screen.getByRole("button", { name: "Next" }));
    totalPages = 1;
    view.rerender(<RecentShopsView onBack={() => {}} onOpenStore={() => {}} />);
    expect(history.useRecentShops).toHaveBeenLastCalledWith(0);
    expect(screen.getByRole("button", { name: /Shop 1/ })).toBeTruthy();
  });

  it("says when nothing was visited", () => {
    history.useRecentShops.mockReturnValue(answer({}));
    render(<RecentShopsView onBack={() => {}} onOpenStore={() => {}} />);
    expect(screen.getByText("No shops visited yet.")).toBeTruthy();
  });
});
