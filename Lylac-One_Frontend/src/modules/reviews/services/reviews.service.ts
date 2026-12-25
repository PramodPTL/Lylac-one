import api from "@/lib/api";
import type { ReadablePublicReview, ReadableStoreReviewList } from "@/types/api";

// Reviews from delivered orders (storefront plan R4, §11). Every call answers 404 while the reviews
// switch is off, so callers ask only when the features call says reviews are on.

export type ReviewKind = "store" | "product";

// GET /api/v1/store/reviews?store=&page=&count=
export async function getStoreReviews(store: string, page = 0, count = 10): Promise<ReadableStoreReviewList> {
  const { data } = await api.get<ReadableStoreReviewList>("/api/v1/store/reviews", { params: { store, page, count } });
  return {
    summary: data?.summary ?? { average: null, count: 0, stars: [0, 0, 0, 0, 0] },
    reviews: Array.isArray(data?.reviews) ? data.reviews : [],
    recordsTotal: data?.recordsTotal ?? 0,
    totalPages: data?.totalPages ?? 0,
  };
}

export interface StoreReviewBody {
  rating: number;
  body?: string | null;
}

// POST, PUT and DELETE /api/v1/auth/orders/{id}/review?store=
export async function writeStoreReview(orderId: number, store: string, body: StoreReviewBody): Promise<ReadablePublicReview> {
  const { data } = await api.post<ReadablePublicReview>(`/api/v1/auth/orders/${orderId}/review`, body, { params: { store } });
  return data;
}

export async function editStoreReview(orderId: number, store: string, body: StoreReviewBody): Promise<ReadablePublicReview> {
  const { data } = await api.put<ReadablePublicReview>(`/api/v1/auth/orders/${orderId}/review`, body, { params: { store } });
  return data;
}

export async function deleteStoreReview(orderId: number, store: string): Promise<void> {
  await api.delete(`/api/v1/auth/orders/${orderId}/review`, { params: { store } });
}

export interface ProductReviewBody {
  rating: number;
  description?: string | null;
  orderId: number;
}

// POST /api/v1/auth/products/{id}/reviews; PUT and DELETE .../reviews/{reviewId}
export async function writeProductReview(productId: number, store: string, body: ProductReviewBody): Promise<ReadablePublicReview> {
  const { data } = await api.post<ReadablePublicReview>(`/api/v1/auth/products/${productId}/reviews`, body, { params: { store } });
  return data;
}

export async function editProductReview(productId: number, reviewId: number, store: string, body: ProductReviewBody): Promise<ReadablePublicReview> {
  const { data } = await api.put<ReadablePublicReview>(`/api/v1/auth/products/${productId}/reviews/${reviewId}`, body, { params: { store } });
  return data;
}

export async function deleteProductReview(productId: number, reviewId: number, store: string): Promise<void> {
  await api.delete(`/api/v1/auth/products/${productId}/reviews/${reviewId}`, { params: { store } });
}

// POST /api/v1/auth/reviews/{kind}/{id}/report?store= : a repeat is accepted quietly
export async function reportReview(kind: ReviewKind, id: number, store: string, reason: string): Promise<void> {
  await api.post(`/api/v1/auth/reviews/${kind}/${id}/report`, { reason }, { params: { store } });
}
