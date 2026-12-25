import { cache } from "react";
import { getStorefrontFeatures } from "@/modules/offers/services/offers.service";
import { getArticle } from "../services/articles.service";

const SLUG = /^[a-z0-9]+(-[a-z0-9]+)*$/;

/**
 * A published article for a server page, once per request; null for an address that is not a slug,
 * while articles are switched off, or when it is not published (storefront plan R5, ADR 0044).
 */
export const loadPublishedArticle = cache(async (slug: string) => {
  if (!SLUG.test(slug)) return null;
  const features = await getStorefrontFeatures();
  if (!features.articles) return null;
  return getArticle(slug);
});
