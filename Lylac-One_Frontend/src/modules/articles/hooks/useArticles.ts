"use client";

import { useQuery } from "@tanstack/react-query";
import { useStorefrontFeatures } from "@/modules/offers/hooks/useOffers";
import { listArticles } from "../services/articles.service";

/** The chosen published articles, in the order chosen, read only while articles are switched on. */
export function useChosenArticles(ids: number[], limit: number) {
  const features = useStorefrontFeatures();
  const enabled = features.articles && ids.length > 0;
  const query = useQuery({
    queryKey: ["articles-chosen", ids.join(","), limit],
    queryFn: () => listArticles({ ids, count: limit }),
    enabled,
    staleTime: 5 * 60_000,
  });
  return { enabled, articles: enabled ? (query.data?.articles ?? []).slice(0, limit) : [] };
}
