import api, { isApiError } from "@/lib/api";
import type { ReadableArticle, ReadableArticleList } from "@/types/api";

// Lylac-One's health article library (storefront plan R5, §9.4). Every route answers 404 while
// articles are switched off, and only reviewed, published articles ever come back.

export type ArticleQuery = { ids?: number[]; category?: string; page?: number; count?: number };

export async function listArticles(query: ArticleQuery = {}): Promise<ReadableArticleList> {
  const params: Record<string, string | number> = { page: query.page ?? 0, count: query.count ?? 12 };
  if (query.ids?.length) params.ids = query.ids.join(",");
  if (query.category) params.category = query.category;
  const { data } = await api.get<ReadableArticleList>("/api/v1/articles", { params });
  return { articles: data?.articles ?? [], recordsTotal: data?.recordsTotal ?? 0, totalPages: data?.totalPages ?? 0 };
}

/** A published article, or null when it is not found (a draft, hidden, archived or switched off). */
export async function getArticle(slug: string): Promise<ReadableArticle | null> {
  try {
    const { data } = await api.get<ReadableArticle>(`/api/v1/articles/${encodeURIComponent(slug)}`);
    return data ? { ...data, blocks: Array.isArray(data.blocks) ? data.blocks : [], related: data.related ?? [] } : null;
  } catch (error) {
    if (isApiError(error) && error.status === 404) return null;
    throw error;
  }
}
