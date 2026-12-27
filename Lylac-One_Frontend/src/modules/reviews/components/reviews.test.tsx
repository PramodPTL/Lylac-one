import { afterEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import type { ReadableOrderReview, ReadableStoreReviewList } from "@/types/api";

const auth = { isAuthed: true };
vi.mock("@/modules/auth/hooks/useAuth", () => ({ useAuth: () => auth }));
const features = { offers: false, reviews: true, articles: false, analytics: false };
vi.mock("@/modules/offers/hooks/useOffers", () => ({ useStorefrontFeatures: () => features }));
vi.mock("sonner", () => ({ toast: { success: vi.fn(), error: vi.fn() } }));
const reviewsState: { enabled: boolean; data: ReadableStoreReviewList | null } = { enabled: false, data: null };
vi.mock("../hooks/useReviews", () => ({
  useStoreReviews: () => ({ ...reviewsState, loading: false, error: false }),
  useStoreReviewPages: () => ({
    enabled: reviewsState.enabled, first: reviewsState.data, reviews: reviewsState.data?.reviews ?? [],
    hasMore: false, loadingMore: false, error: false, more: () => {},
  }),
}));
const writeStoreReview = vi.fn(async (...args: unknown[]) => ({ id: 1, args }));
const reportReview = vi.fn(async (...args: unknown[]) => void args);
vi.mock("../services/reviews.service", () => ({
  writeStoreReview: (...a: unknown[]) => writeStoreReview(...a),
  editStoreReview: vi.fn(), deleteStoreReview: vi.fn(), writeProductReview: vi.fn(), editProductReview: vi.fn(),
  deleteProductReview: vi.fn(), reportReview: (...a: unknown[]) => reportReview(...a),
}));

import { OrderReviewPanel } from "./OrderReviewPanel";
import { ReviewItem } from "./ReviewItem";
import { StoreReviewsBlock } from "./StoreReviewsBlock";

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
  reviewsState.enabled = false;
  reviewsState.data = null;
  auth.isAuthed = true;
});

const list = (count: number, average: number | null): ReadableStoreReviewList => ({
  summary: { average, count, stars: [0, 0, 0, count, 0] },
  reviews: [{ id: 7, rating: 4, text: "Quick delivery", month: "2026-12", firstName: "Asha", verified: true, edited: true, reply: "Thank you", repliedAt: "2026-12-20" }],
  recordsTotal: count, totalPages: 1,
});

describe("reviews (storefront plan §8.9)", () => {
  it("shows a review with its first name, month, verified order, edit mark and the pharmacy's reply", () => {
    render(<ul><ReviewItem review={list(1, null).reviews[0]} kind="store" storeCode="CITYCARE" storeName="City Care" /></ul>);
    expect(screen.getByRole("img", { name: "4 out of 5 stars" })).toBeTruthy();
    expect(screen.getByText("Verified order")).toBeTruthy();
    expect(screen.getByText("Asha · December 2026 · edited")).toBeTruthy();
    expect(screen.getByText("Reply from City Care")).toBeTruthy();
  });

  it("lets a signed-in customer report a review with a reason, and hides Report when signed out", async () => {
    render(<ul><ReviewItem review={list(1, null).reviews[0]} kind="product" storeCode="CITYCARE" storeName="City Care" /></ul>);
    fireEvent.click(screen.getByRole("button", { name: "Report this review" }));
    fireEvent.change(screen.getByLabelText("Why are you reporting this review?"), { target: { value: "Not true" } });
    fireEvent.click(screen.getByRole("button", { name: "Send report" }));
    await waitFor(() => expect(reportReview).toHaveBeenCalledWith("product", 7, "CITYCARE", "Not true"));
    expect(await screen.findByText("Thank you. Lylac-One will look at this review.")).toBeTruthy();
    cleanup();
    auth.isAuthed = false;
    render(<ul><ReviewItem review={list(1, null).reviews[0]} kind="store" storeCode="CITYCARE" storeName="City Care" /></ul>);
    expect(screen.queryByRole("button", { name: "Report this review" })).toBeNull();
  });

  it("shows nothing while reviews are off, and no average under three reviews", () => {
    const { container } = render(<StoreReviewsBlock storeCode="CITYCARE" storeName="City Care" />);
    expect(container.innerHTML).toBe("");
    reviewsState.enabled = true;
    reviewsState.data = list(2, null);
    render(<StoreReviewsBlock storeCode="CITYCARE" storeName="City Care" />);
    expect(screen.getByText("2 reviews")).toBeTruthy();
    expect(screen.queryByText(/out of 5 from/)).toBeNull();
  });

  it("asks how the pharmacy was on a delivered order and posts the review", async () => {
    const review: ReadableOrderReview = { canReview: true, products: [{ productId: 101, name: "ORS sachets", canReview: true }] };
    const changed = vi.fn();
    render(<OrderReviewPanel review={review} orderId={5012} storeCode="CITYCARE" storeName="City Care" onChanged={changed} />);
    expect(screen.getByRole("heading", { name: "How was City Care?" })).toBeTruthy();
    expect(screen.getByText("Prescription medicines are not reviewed.")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "Post review" }));
    expect(await screen.findByText("Choose from 1 to 5 stars.")).toBeTruthy();
    const group = screen.getByRole("group", { name: "Your rating for City Care" });
    fireEvent.click(group.querySelectorAll("input[type=radio]")[3]);
    fireEvent.change(screen.getByLabelText("Your words (optional)"), { target: { value: "Kind staff" } });
    fireEvent.click(screen.getByRole("button", { name: "Post review" }));
    await waitFor(() => expect(writeStoreReview).toHaveBeenCalledWith(5012, "CITYCARE", { rating: 4, body: "Kind staff" }));
    expect(changed).toHaveBeenCalled();
  });

  it("shows nothing for an order while reviews are off", () => {
    const { container } = render(<OrderReviewPanel review={null} orderId={1} storeCode="CITYCARE" storeName="City Care" onChanged={() => {}} />);
    expect(container.innerHTML).toBe("");
    features.reviews = false;
    const review: ReadableOrderReview = { canReview: true, products: [] };
    const off = render(<OrderReviewPanel review={review} orderId={1} storeCode="CITYCARE" storeName="City Care" onChanged={() => {}} />);
    expect(off.container.innerHTML).toBe("");
    features.reviews = true;
  });
});
